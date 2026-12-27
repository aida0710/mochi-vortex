/*
 * Copyright 2026 Masaki Aida.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.jagrosh.vortex.channelexport;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.List;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * エクスポート1件を、最初から最後まで実行する。メッセージを取得してアーカイブのディレクトリに書き、ZIPにまとめて保存する。
 */
public class ChannelExportJob implements Runnable
{
    private final static Logger LOG = LoggerFactory.getLogger(ChannelExportJob.class);
    
    private final Function<MediaSaver,ExportSource> sourceFactory;
    private final ArchiveAppearance appearance;
    private final ChannelExportStore store;
    private final long maxArchiveBytes;
    private volatile ChannelExport state;
    private volatile boolean isCancelled;
    
    /**
     * アーカイブのページの書き方。
     *
     * @param guildName 一覧のページに書く、サーバーの名前
     * @param zone      投稿の日時を書くタイムゾーン
     */
    public record ArchiveAppearance(String guildName, ExportLabels labels, ZoneId zone) {}
    
    /**
     * 取り消されたエクスポートの実行を、途中でやめるための例外。
     */
    private static class CancelledException extends RuntimeException {}
    
    /**
     * @param queued        受け付けた直後の状態
     * @param sourceFactory ファイルの保存先を受け取って、メッセージの取得元を作る
     */
    public ChannelExportJob(ChannelExport queued, Function<MediaSaver,ExportSource> sourceFactory, ArchiveAppearance appearance, 
            ChannelExportStore store, long maxArchiveBytes)
    {
        this.state = queued;
        this.sourceFactory = sourceFactory;
        this.appearance = appearance;
        this.store = store;
        this.maxArchiveBytes = maxArchiveBytes;
    }
    
    /**
     * @return いまの進み具合
     */
    public ChannelExport state()
    {
        return state;
    }
    
    /**
     * 実行を取り消す。実行中なら次のメッセージの前でやめ、作りかけのファイルを消す。
     */
    public void cancel()
    {
        isCancelled = true;
    }

    @Override
    public void run()
    {
        Path workspace = store.workspaceOf(state);
        try
        {
            throwIfCancelled();
            int unsavedFiles = writeArchive(workspace);
            ArchiveZipper.zip(workspace, store.archiveOf(state));
            throwIfCancelled();
            state = state.completed(Files.size(store.archiveOf(state)), unsavedFiles);
            store.save(state);
            LOG.info("Channel export " + state.id() + " of " + state.guildId() + " completed: " + state.messageCount() + " messages, " 
                    + state.sizeBytes() + " bytes");
        }
        catch(CancelledException cancelled)
        {
            LOG.info("Channel export " + state.id() + " of " + state.guildId() + " was cancelled");
            deleteQuietly(store.archiveOf(state));
        }
        catch(IOException | RuntimeException failure)
        {
            LOG.error("Channel export " + state.id() + " of " + state.guildId() + " failed", failure);
            // 失敗したことを一覧に出せるように、状態だけを残す（書きかけのZIPは残さない）
            state = state.failed();
            store.save(state);
            deleteQuietly(store.archiveOf(state));
        }
        finally
        {
            store.deleteWorkspace(state);
        }
    }
    
    /**
     * @return 保存しなかったファイルの数
     */
    private int writeArchive(Path workspace)
    {
        ArchiveBudget budget = new ArchiveBudget(maxArchiveBytes);
        DiscordMediaSaver media = new DiscordMediaSaver(workspace, budget);
        ExportSource source = sourceFactory.apply(media);
        List<ExportedChannel> channels = source.channels();
        state = state.started(channels.size());
        ExportArchiveWriter archive = new ExportArchiveWriter(workspace, appearance.labels(), appearance.zone(), budget);
        for(int i = 0; i < channels.size(); i++)
        {
            int channelsDone = i;
            try(ChannelPageWriter pages = archive.startChannel(channels.get(i)))
            {
                source.forEachMessage(channels.get(i), message -> 
                {
                    throwIfCancelled();
                    pages.add(message);
                    state = state.progressed(channelsDone, state.messageCount() + 1, budget.usedBytes());
                });
            }
            state = state.progressed(channelsDone + 1, state.messageCount(), budget.usedBytes());
        }
        archive.writeIndex(state, appearance.guildName(), media.unsavedCount());
        return media.unsavedCount();
    }
    
    private void throwIfCancelled()
    {
        if(isCancelled)
            throw new CancelledException();
    }
    
    private static void deleteQuietly(Path file)
    {
        try
        {
            Files.deleteIfExists(file);
        }
        catch(IOException failure)
        {
            LOG.warn("Could not delete " + file + ": " + failure);
        }
    }
}
