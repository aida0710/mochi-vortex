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
package com.jagrosh.vortex.web;

import com.jagrosh.vortex.channelexport.ChannelExport;
import com.jagrosh.vortex.channelexport.ChannelExportService;
import com.jagrosh.vortex.config.InvalidSettingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;

/**
 * チャンネルのエクスポートを、Webの設定画面と受け渡す形へ変換する。
 */
public class ChannelExportApi
{
    private final ChannelExportService exports;
    
    public ChannelExportApi(ChannelExportService exports)
    {
        this.exports = exports;
    }
    
    /**
     * @param status              QUEUED、RUNNING、COMPLETED、FAILED
     * @param expiresEpochSeconds 自動で削除される時刻
     */
    public record ExportView(String id, String channelId, String channelName, boolean includesThreads, String status, String requesterName, 
            long createdEpochSeconds, long expiresEpochSeconds, int channelsDone, int channelsTotal, long messageCount, long sizeBytes, int unsavedFiles) {}
    
    /**
     * @param enabled             このBotでエクスポートを使えるならtrue
     * @param maxArchiveMegabytes 1回のエクスポートで保存する量の上限
     * @param maxExports          1つのサーバーで保存しておけるエクスポートの数
     */
    public record ExportsView(boolean enabled, int retentionDays, long maxArchiveMegabytes, int maxExports, List<ExportView> exports) {}
    
    public record ExportRequest(String channelId, boolean includesThreads) {}
    
    /**
     * @param file               ZIPファイル
     * @param contentDisposition ダウンロードするファイルの名前を知らせるヘッダーの値
     */
    public record Download(Path file, String contentDisposition) {}
    
    /**
     * @param viewer 一覧を見ている人。この人が開けるエクスポートだけを返す
     */
    public ExportsView read(Member viewer)
    {
        long retentionSeconds = exports.config().retentionSeconds();
        return new ExportsView(exports.isEnabled(), exports.config().retentionDays(), exports.config().maxArchiveMegabytes(), 
                ChannelExportService.MAX_EXPORTS_PER_GUILD, 
                exports.visibleTo(viewer).stream()
                        .map(export -> new ExportView(export.id(), Long.toUnsignedString(export.channelId()), export.channelName(), 
                                export.includesThreads(), export.status().name(), export.requesterName(), export.createdEpochSeconds(), 
                                export.createdEpochSeconds() + retentionSeconds, export.channelsDone(), export.channelsTotal(), 
                                export.messageCount(), export.sizeBytes(), export.unsavedFiles()))
                        .toList());
    }
    
    public void request(Member requester, ExportRequest request)
    {
        GuildChannel channel = request.channelId() == null ? null : requester.getGuild().getGuildChannelById(EntityIds.require(request.channelId()));
        if(channel == null)
            throw new InvalidSettingException("entityMissing");
        exports.request(requester, channel, request.includesThreads());
    }
    
    /**
     * @return 削除または取り消したならtrue
     */
    public boolean delete(Member member, String exportId)
    {
        return exports.delete(member, exportId);
    }
    
    /**
     * @return ダウンロードするファイル。完了したエクスポートが無い、または開けない人ならnull
     */
    public Download download(Member member, String exportId)
    {
        return exports.find(member, exportId)
                .filter(export -> export.status() == ChannelExport.Status.COMPLETED)
                .map(export -> new Download(exports.archiveOf(export), contentDisposition(export)))
                .orElse(null);
    }
    
    /**
     * @return チャンネル名を含むファイル名。日本語などの名前は filename* で渡し、対応していないブラウザ向けに英数字だけの名前も付ける
     */
    private static String contentDisposition(ChannelExport export)
    {
        String asciiName = "channel-export-" + Long.toUnsignedString(export.channelId()) + ".zip";
        String encodedName = URLEncoder.encode(export.channelName() + "-" + Long.toUnsignedString(export.channelId()) + ".zip", StandardCharsets.UTF_8)
                .replace("+", "%20");
        return "attachment; filename=\"" + asciiName + "\"; filename*=UTF-8''" + encodedName;
    }
}
