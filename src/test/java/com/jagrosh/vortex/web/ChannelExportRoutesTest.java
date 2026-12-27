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

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.channelexport.ChannelExport;
import com.jagrosh.vortex.channelexport.ChannelExport.Request;
import com.jagrosh.vortex.channelexport.ChannelExportConfig;
import com.jagrosh.vortex.channelexport.ChannelExportService;
import com.jagrosh.vortex.channelexport.ChannelExportStore;
import com.jagrosh.vortex.i18n.Language;
import com.jagrosh.vortex.i18n.Messages;
import com.jagrosh.vortex.web.SessionStore.User;
import io.javalin.Javalin;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.sharding.ShardManager;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

/**
 * 設定画面からのエクスポートの一覧・ダウンロード・削除を、本物のHTTPサーバーで確かめる。Discordの部分（サーバーとメンバー）だけを代役にする。
 */
public class ChannelExportRoutesTest
{
    private final static String GUILD_ID = "100000000000000001";
    private final static long CHANNEL_ID = 200000000000000001L;
    private final static long REQUESTER_ID = 400000000000000001L;
    private final static long OTHER_MANAGER_ID = 400000000000000002L;
    private final static byte[] ARCHIVE_BYTES = "ZIPファイルの中身の代わり".getBytes(StandardCharsets.UTF_8);
    private final static int UNPROCESSABLE = 422;
    
    private final HttpClient client = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();
    private final SessionStore sessions = new SessionStore();
    private Javalin server;
    private ChannelExportStore store;
    private Guild guild;
    private ChannelExport completed;
    private String requesterSession;
    private String otherManagerSession;
    
    @Before
    public void startServerWithOneCompletedExport() throws Exception
    {
        Path directory = Files.createTempDirectory("channel-export-routes");
        store = new ChannelExportStore(directory);
        completed = ChannelExport.queued(store.newId(), 
                new Request(Long.parseLong(GUILD_ID), CHANNEL_ID, "運営の相談", false, REQUESTER_ID, "もち"), 1_800_000_000L)
                .started(1).completed(ARCHIVE_BYTES.length, 0);
        store.save(completed);
        Files.write(store.archiveOf(completed), ARCHIVE_BYTES);
        
        // エクスポートは無効のBot（新しいエクスポートは受け付けないが、作成済みのものは開ける）
        WebConfig config = new WebConfig(true, 0, "http://localhost", "client-id", "client-secret", "no-web-files", 0);
        Vortex vortex = mock(Vortex.class);
        guild = guildWithManagers(REQUESTER_ID, OTHER_MANAGER_ID);
        ShardManager shards = mock(ShardManager.class);
        when(shards.getGuildById(GUILD_ID)).thenReturn(guild);
        when(vortex.getShardManager()).thenReturn(shards);
        when(vortex.getWebConfig()).thenReturn(config);
        when(vortex.getMessageCatalog()).thenReturn(new Messages());
        when(vortex.getDefaultLanguage()).thenReturn(Language.JAPANESE);
        when(vortex.getChannelExportService()).thenReturn(new ChannelExportService(vortex, new ChannelExportConfig(false, 1024, 4096, 7), directory));
        
        server = new WebServer(vortex, config, sessions).start();
        requesterSession = sessions.create(new User(REQUESTER_ID, "requester", null));
        otherManagerSession = sessions.create(new User(OTHER_MANAGER_ID, "manager", null));
    }
    
    @After
    public void stopServer()
    {
        server.stop();
    }
    
    /** 「サーバー管理」だけを持つメンバーがいるサーバー。エクスポートしたチャンネルは、もう無い */
    private static Guild guildWithManagers(long... memberIds)
    {
        Guild guild = mock(Guild.class);
        when(guild.getIdLong()).thenReturn(Long.parseLong(GUILD_ID));
        for(long memberId: memberIds)
        {
            Member member = mock(Member.class);
            when(member.getIdLong()).thenReturn(memberId);
            when(member.getGuild()).thenReturn(guild);
            when(member.hasPermission(Permission.MANAGE_SERVER)).thenReturn(true);
            when(guild.getMemberById(memberId)).thenReturn(member);
        }
        return guild;
    }
    
    @Test
    public void theRequesterDownloadsTheExportAsAFile() throws Exception
    {
        JsonNode listed = mapper.readTree(send("GET", "", requesterSession, true).body());
        assertEquals(completed.id(), listed.get("exports").get(0).get("id").asText());
        assertEquals("COMPLETED", listed.get("exports").get(0).get("status").asText());
        
        HttpResponse<byte[]> download = send("GET", "/" + completed.id() + "/download", requesterSession, true);
        assertEquals(200, download.statusCode());
        assertArrayEquals(ARCHIVE_BYTES, download.body());
        assertEquals("application/zip", download.headers().firstValue("Content-Type").orElseThrow());
        assertEquals(ARCHIVE_BYTES.length, download.headers().firstValueAsLong("Content-Length").orElseThrow());
        // ブラウザがページとして表示せず、ファイルとして保存する
        assertTrue(download.headers().firstValue("Content-Disposition").orElseThrow().startsWith("attachment; filename=\"channel-export-" + CHANNEL_ID + ".zip\""));
    }
    
    @Test
    public void anotherManagerNeitherSeesNorDownloadsTheExport() throws Exception
    {
        assertEquals(0, mapper.readTree(send("GET", "", otherManagerSession, true).body()).get("exports").size());
        assertEquals(404, send("GET", "/" + completed.id() + "/download", otherManagerSession, true).statusCode());
        assertEquals(404, send("DELETE", "/" + completed.id(), otherManagerSession, true).statusCode());
        assertTrue(Files.exists(store.archiveOf(completed)));
    }
    
    @Test
    public void nothingIsServedWithoutLoggingIn() throws Exception
    {
        assertEquals(401, send("GET", "/" + completed.id() + "/download", "not-a-session", true).statusCode());
    }
    
    @Test
    public void deletingRemovesTheFileAndNeedsTheRequestHeader() throws Exception
    {
        // ほかのサイトのページから送られたリクエストでは、削除しない
        assertEquals(403, send("DELETE", "/" + completed.id(), requesterSession, false).statusCode());
        assertTrue(Files.exists(store.archiveOf(completed)));
        
        HttpResponse<byte[]> deleted = send("DELETE", "/" + completed.id(), requesterSession, true);
        assertEquals(200, deleted.statusCode());
        assertEquals(0, mapper.readTree(deleted.body()).get("exports").size());
        assertFalse(Files.exists(store.archiveOf(completed)));
    }
    
    @Test
    public void aNewExportIsRefusedWhileExportsAreNotEnabled() throws Exception
    {
        when(guild.getGuildChannelById(CHANNEL_ID)).thenReturn(mock(TextChannel.class));
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + server.port() + "/api/guilds/" + GUILD_ID + "/channel-exports"))
                .header("Cookie", "vortex_session=" + requesterSession)
                .header("X-Vortex-Request", "1")
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString("{\"channelId\": \"" + CHANNEL_ID + "\", \"includesThreads\": false}")).build();
        HttpResponse<String> refused = client.send(request, BodyHandlers.ofString());
        assertEquals(refused.body(), UNPROCESSABLE, refused.statusCode());
        assertTrue(refused.body(), refused.body().contains("チャンネルのエクスポートが有効になっていません"));
        assertFalse(mapper.readTree(send("GET", "", requesterSession, true).body()).get("enabled").asBoolean());
    }
    
    private HttpResponse<byte[]> send(String method, String path, String sessionId, boolean withRequestHeader) throws Exception
    {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + server.port() + "/api/guilds/" + GUILD_ID + "/channel-exports" + path))
                .header("Cookie", "vortex_session=" + sessionId)
                .method(method, BodyPublishers.noBody());
        if(withRequestHeader)
            request.header("X-Vortex-Request", "1");
        return client.send(request.build(), BodyHandlers.ofByteArray());
    }
}
