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

import com.jagrosh.vortex.channelexport.ChannelExport.Request;
import com.jagrosh.vortex.channelexport.ChannelExport.Status;
import com.jagrosh.vortex.channelexport.ChannelExportJob.ArchiveAppearance;
import com.jagrosh.vortex.i18n.Language;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.i18n.Messages;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

/**
 * エクスポートの実行を、Discordの代わりに決まったメッセージを返す取得元で確かめる。
 */
public class ChannelExportJobTest
{
    private final static long GUILD_ID = 100L;
    private final static ExportedChannel CHANNEL = new ExportedChannel(200L, "雑談", "TEXT", null);
    private final static ExportedChannel THREAD = new ExportedChannel(300L, "<質問>", "GUILD_PUBLIC_THREAD", "雑談");
    // 1ページに収まらない数（1ページは500件）
    private final static int CHANNEL_MESSAGE_COUNT = 501;
    private final static ArchiveAppearance APPEARANCE = new ArchiveAppearance("もちサーバー", 
            new ExportLabels(new Localizer(new Messages(), Language.JAPANESE)), ZoneId.of("Asia/Tokyo"));
    private final static long MAX_ARCHIVE_BYTES = 10 * 1024 * 1024;
    
    private Path directory;
    private ChannelExportStore store;
    private ChannelExport queued;
    
    @Before
    public void createStore() throws Exception
    {
        directory = Files.createTempDirectory("channel-export-job");
        store = new ChannelExportStore(directory);
        queued = ChannelExport.queued(store.newId(), new Request(GUILD_ID, CHANNEL.id(), CHANNEL.name(), true, 10L, "もち"), 
                ExportedMessages.CREATED_EPOCH_SECONDS);
    }
    
    /**
     * チャンネルに CHANNEL_MESSAGE_COUNT 件（最後の1件は最初のメッセージへの返信）、スレッドに1件のメッセージを持つ取得元。
     */
    private static class TwoChannelSource implements ExportSource
    {
        @Override
        public List<ExportedChannel> channels()
        {
            return List.of(CHANNEL, THREAD);
        }

        @Override
        public void forEachMessage(ExportedChannel channel, Consumer<ExportedMessage> receiver)
        {
            if(channel.equals(THREAD))
            {
                receiver.accept(ExportedMessages.text(9000L, "スレッドのメッセージ"));
                return;
            }
            for(long id = 1; id < CHANNEL_MESSAGE_COUNT; id++)
                receiver.accept(ExportedMessages.text(id, "メッセージ" + id));
            receiver.accept(ExportedMessages.reply(CHANNEL_MESSAGE_COUNT, 1L));
        }
    }
    
    @Test
    public void aCompletedExportIsAZipOfPagesAndDataForEveryChannel() throws Exception
    {
        ChannelExportJob job = new ChannelExportJob(queued, media -> new TwoChannelSource(), APPEARANCE, store, MAX_ARCHIVE_BYTES);
        job.run();
        
        ChannelExport completed = store.find(GUILD_ID, queued.id()).orElseThrow();
        assertEquals(Status.COMPLETED, completed.status());
        assertEquals(CHANNEL_MESSAGE_COUNT + 1, completed.messageCount());
        assertEquals(2, completed.channelsDone());
        assertEquals(Files.size(store.archiveOf(completed)), completed.sizeBytes());
        assertFalse("the workspace is removed", Files.exists(store.workspaceOf(completed)));
        
        Map<String,String> entries = unzip(store.archiveOf(completed));
        assertEquals(List.of("data/200.json", "data/300.json", "index.html", "pages/200-0001.html", "pages/200-0002.html", "pages/300-0001.html", "style.css"), 
                entries.keySet().stream().sorted().toList());
        
        String index = entries.get("index.html");
        assertTrue(index, index.contains("<a href=\"pages/200-0001.html\">雑談</a></td><td class=\"count\">501</td>"));
        assertTrue(index, index.contains("<a href=\"pages/300-0001.html\">&lt;質問&gt;</a></td><td class=\"count\">1</td>"));
        assertTrue(index, index.contains("もちサーバー"));
        
        // 1ページ目から2ページ目へ進めて、2ページ目の返信から1ページ目の返信先へ戻れる
        assertTrue(entries.get("pages/200-0001.html").contains("<a href=\"200-0002.html\">次のページ</a>"));
        String secondPage = entries.get("pages/200-0002.html");
        assertTrue(secondPage, secondPage.contains("<a href=\"200-0001.html\">前のページ</a>"));
        assertTrue(secondPage, secondPage.contains("href=\"200-0001.html#m1\""));
        assertFalse(secondPage, secondPage.contains("次のページ"));
        
        JSONObject data = new JSONObject(entries.get("data/200.json"));
        assertEquals("雑談", data.getJSONObject("channel").getString("name"));
        assertEquals(CHANNEL_MESSAGE_COUNT, data.getJSONArray("messages").length());
        assertEquals("1", data.getJSONArray("messages").getJSONObject(CHANNEL_MESSAGE_COUNT - 1).getString("replyTo"));
    }
    
    @Test
    public void aChannelWithoutMessagesStillGetsAPage() throws Exception
    {
        ExportSource empty = new ExportSource()
        {
            @Override
            public List<ExportedChannel> channels()
            {
                return List.of(CHANNEL);
            }

            @Override
            public void forEachMessage(ExportedChannel channel, Consumer<ExportedMessage> receiver) {}
        };
        new ChannelExportJob(queued, media -> empty, APPEARANCE, store, MAX_ARCHIVE_BYTES).run();
        
        Map<String,String> entries = unzip(store.archiveOf(queued));
        assertTrue(entries.get("pages/200-0001.html").contains("メッセージはありません。"));
        assertEquals(0, new JSONObject(entries.get("data/200.json")).getJSONArray("messages").length());
    }
    
    @Test
    public void aFailedExportKeepsItsStateButNoFiles()
    {
        ExportSource broken = new TwoChannelSource()
        {
            @Override
            public void forEachMessage(ExportedChannel channel, Consumer<ExportedMessage> receiver)
            {
                receiver.accept(ExportedMessages.text(1L, "最初の1件"));
                throw new IllegalStateException("Discord did not answer");
            }
        };
        new ChannelExportJob(queued, media -> broken, APPEARANCE, store, MAX_ARCHIVE_BYTES).run();
        
        assertEquals(Status.FAILED, store.find(GUILD_ID, queued.id()).orElseThrow().status());
        assertFalse(Files.exists(store.archiveOf(queued)));
        assertFalse(Files.exists(store.workspaceOf(queued)));
    }
    
    @Test
    public void aCancelledExportLeavesNothingBehind()
    {
        ChannelExportJob job = new ChannelExportJob(queued, media -> new TwoChannelSource(), APPEARANCE, store, MAX_ARCHIVE_BYTES);
        job.cancel();
        job.run();
        
        assertTrue(store.find(GUILD_ID, queued.id()).isEmpty());
        assertFalse(Files.exists(store.archiveOf(queued)));
        assertFalse(Files.exists(store.workspaceOf(queued)));
    }
    
    private static Map<String,String> unzip(Path zipFile) throws Exception
    {
        Map<String,String> entries = new LinkedHashMap<>();
        try(InputStream file = Files.newInputStream(zipFile); ZipInputStream zip = new ZipInputStream(file))
        {
            for(ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry())
                entries.put(entry.getName(), new String(zip.readAllBytes(), StandardCharsets.UTF_8));
        }
        return entries;
    }
}
