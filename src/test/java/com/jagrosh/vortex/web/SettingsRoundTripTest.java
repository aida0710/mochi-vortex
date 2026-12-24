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
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.automod.AutoMod;
import com.jagrosh.vortex.config.GuildConfigService;
import com.jagrosh.vortex.custommessage.CustomMessageService;
import com.jagrosh.vortex.database.Database;
import com.jagrosh.vortex.forum.ForumSupportService;
import com.jagrosh.vortex.i18n.Language;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.i18n.Messages;
import com.jagrosh.vortex.level.LevelSettingsService;
import com.jagrosh.vortex.logging.ModLogger;
import com.jagrosh.vortex.web.SessionStore.User;
import io.javalin.Javalin;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.SelfMember;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.ForumChannel;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.forums.ForumTag;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.sharding.ShardManager;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 設定画面が受け取った設定をそのまま送り返しても、全部の項目を保存できること。
 * HTTPサーバーとデータベースは本物を使い、Discordの部分（サーバー、ロール、チャンネル、権限）だけを代役にする。
 */
public class SettingsRoundTripTest
{
    private final static String GUILD_ID = "100000000000000001";
    private final static String CHANNEL_ID = "200000000000000001";
    private final static String ROLE_ID = "300000000000000001";
    private final static String FORUM_ID = "600000000000000001";
    private final static String OPENED_TAG_ID = "700000000000000001";
    private final static String ANSWERED_TAG_ID = "700000000000000002";
    private final static String RESOLVED_TAG_ID = "700000000000000003";
    private final static String PAPER_TAG_ID = "700000000000000006";
    private final static long USER_ID = 400000000000000001L;
    
    /** 保存先のパスから、GuildConfig での項目の名前への対応（web/src/api/client.ts の save〜 と同じ組） */
    private final static Map<String,String> SECTIONS = new LinkedHashMap<>();
    static
    {
        // AutoModのルールは処罰が無いと有効にできないので、処罰を先に保存する
        SECTIONS.put("punishments", "punishments");
        SECTIONS.put("general", "general");
        SECTIONS.put("automod", "automod");
        SECTIONS.put("spam-rules", "spamRules");
        SECTIONS.put("custom-messages", "customMessages");
        SECTIONS.put("forum-supports", "forumSupports");
        SECTIONS.put("levels", "levels");
        SECTIONS.put("new-member-restrictions", "newMemberRestrictions");
        SECTIONS.put("filters", "filters");
        SECTIONS.put("ignores", "ignores");
        SECTIONS.put("invite-whitelist", "inviteWhitelist");
    }
    
    /** 全部の項目に、既定とは違う値を入れた設定 */
    private final static String EDITED_CONFIG = """
            {"punishments": [{"strikes": 3, "action": "MUTE", "minutes": 10}, {"strikes": 9, "action": "BAN", "minutes": 0}],
             "general": {"moderatorRoleIds": ["%2$s"], "mutedRoleId": "%2$s", "timezone": "Asia/Tokyo", "botLanguage": "en", "modLogChannelId": "%1$s"},
             "automod": {"inviteStrikes": 1, "referralStrikes": 2, "copypastaStrikes": 3, "everyoneStrikes": 4, "maxLines": 5, "maxMentions": 6, "maxRoleMentions": 7,
                         "duplicateStrikes": 8, "duplicateDeleteThreshold": 9, "duplicateStrikeThreshold": 10, "dehoistCharacter": "#", "raidJoins": 11, "raidSeconds": 12, "resolveLinks": true},
             "spamRules": {"emojis": {"limit": 10, "strikes": 1}, "caps": {"limit": 70, "strikes": 2}, "zalgo": {"limit": 0, "strikes": 3},
                           "links": {"limit": 0, "strikes": 0}, "attachments": {"limit": 5, "strikes": 4}, "flood": {"limit": 7, "strikes": 5}},
             "customMessages": {"messages": [{"event": "memberJoin", "channelId": null, "directMessage": true, "template": "ようこそ 🎉\\n{server}"},
                                             {"event": "memberLeave", "channelId": "%1$s", "directMessage": false, "template": "{user}"},
                                             {"event": "linkRedirect", "channelId": "%1$s", "directMessage": false, "template": "{user} {channel}"}], "pauseJoinsInRaid": true},
             "forumSupports": [{"forumId": "%3$s", "enabled": true, "staffRoleIds": ["%2$s"], "notifyChannelId": "%1$s", "digestHour": 0,
                                "statuses": [{"tagId": "%6$s", "buttonStyle": "success", "requiresReason": true, "notifies": true, "closes": true},
                                             {"tagId": "%5$s", "buttonStyle": "primary", "requiresReason": false, "notifies": false, "closes": false},
                                             {"tagId": "%4$s", "buttonStyle": "danger", "requiresReason": false, "notifies": true, "closes": false}],
                                "openedTagId": "%4$s", "staffRepliedTagId": "%5$s", "resolvedTagId": "%6$s", "inactiveDays": 3, "reopens": true,
                                "questionnaireTitle": "質問者のサーバー環境", "questions": [{"label": "サーバーソフト", "options": ["Paper", "Fabric"], "tagIds": {"Paper": "%7$s"}},
                                              {"label": "サーバーバージョン", "options": [], "tagIds": {}}]}],
             "levels": {"enabled": true, "cooldownSeconds": 30, "squareCoefficient": 5, "linearCoefficient": 50, "notifyChannelId": "%1$s",
                        "message": "{mention} {level}", "rewards": [{"level": 5, "roleId": "%2$s"}], "removesPreviousRewards": true, "excludedChannelIds": ["%1$s"]},
             "newMemberRestrictions": {"messages": 10, "links": 60, "attachments": 0, "mentions": 1440},
             "filters": [{"name": "暴言", "strikes": 2, "content": "ばか* \\"a b\\""}],
             "ignores": {"roleIds": ["%2$s"], "channelIds": ["%1$s"]},
             "inviteWhitelist": ["500000000000000001"]}
            """.formatted(CHANNEL_ID, ROLE_ID, FORUM_ID, OPENED_TAG_ID, ANSWERED_TAG_ID, RESOLVED_TAG_ID, PAPER_TAG_ID);
    
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient client = HttpClient.newHttpClient();
    private final SessionStore sessions = new SessionStore();
    private Database database;
    private Javalin server;
    private String sessionId;
    
    @Before
    public void startServer() throws Exception
    {
        database = new Database("mem:vortex-settings-round-trip", "sa", "");
        // ポート0は、空いているポートを選ばせる指定
        WebConfig config = new WebConfig(true, 0, "http://localhost", "client-id", "client-secret", "no-web-files", 0);
        server = new WebServer(vortex(database, config), config, sessions).start();
        sessionId = sessions.create(new User(USER_ID, "tester", null));
    }
    
    @After
    public void stopServer()
    {
        server.stop();
        database.shutdown();
    }
    
    @Test
    public void untouchedSettingsCanBeSavedFromEveryPage() throws Exception
    {
        assertEverySectionIsKeptWhenSaved(readConfig());
    }
    
    @Test
    public void editedSettingsAreSavedFromEveryPageAndCanBeSavedAgain() throws Exception
    {
        assertEverySectionIsKeptWhenSaved(mapper.readTree(EDITED_CONFIG));
        assertEverySectionIsKeptWhenSaved(readConfig());
    }
    
    @Test
    public void recommendedSettingsAreAppliedAsAnnounced() throws Exception
    {
        JsonNode announced = readConfig().get("recommended");
        JsonNode applied = send("POST", "recommended", "");
        assertEquals(announced.get("punishments"), applied.get("punishments"));
        assertEquals(announced.get("automod"), applied.get("automod"));
    }
    
    @Test
    public void everySettingTheServerReturnsHasAPlaceToBeSaved() throws Exception
    {
        // 設定を増やしたときに、SECTIONS への追加を忘れるとここで分かる。下は表示のためだけの項目
        List<String> displayOnly = List.of("guild", "channels", "roles", "mutedRoleFallbackName", "canResolveLinks", "raidMode", "customMessageEvents", "standardLogGroups", "forums", 
                "levelMessageVariables", "recommended");
        readConfig().fieldNames().forEachRemaining(name -> assertTrue(name, SECTIONS.containsValue(name) || displayOnly.contains(name)));
    }
    
    private void assertEverySectionIsKeptWhenSaved(JsonNode config) throws Exception
    {
        for(Map.Entry<String,String> section: SECTIONS.entrySet())
        {
            JsonNode value = config.get(section.getValue());
            JsonNode body = section.getKey().equals("spam-rules") ? asSentByTheWebPage(value) : value;
            assertEquals(section.getKey(), value, send("PUT", section.getKey(), body.toString()).get(section.getValue()));
            assertEquals(section.getKey(), value, readConfig().get(section.getValue()));
        }
    }
    
    /**
     * @return 追加の検査の設定を、画面が送る「検査の名前つきの設定」の並びにしたもの（web/src/api/client.ts の saveSpamRules）
     */
    private ArrayNode asSentByTheWebPage(JsonNode spamRules)
    {
        ArrayNode settings = mapper.createArrayNode();
        spamRules.fields().forEachRemaining(rule -> settings.add(((ObjectNode)rule.getValue().deepCopy()).put("rule", rule.getKey())));
        return settings;
    }
    
    private JsonNode readConfig() throws Exception
    {
        return send("GET", "config", "");
    }
    
    private JsonNode send(String method, String path, String body) throws Exception
    {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + server.port() + "/api/guilds/" + GUILD_ID + "/" + path))
                .header("Cookie", "vortex_session=" + sessionId)
                .header("X-Vortex-Request", "1")
                .method(method, BodyPublishers.ofString(body)).build();
        HttpResponse<String> response = client.send(request, BodyHandlers.ofString());
        assertEquals(method + " " + path + ": " + response.body(), 200, response.statusCode());
        return mapper.readTree(response.body());
    }
    
    // ---- Discordの代役
    
    private static Vortex vortex(Database database, WebConfig config)
    {
        Guild guild = guild();
        ShardManager shards = mock(ShardManager.class);
        when(shards.getGuildById(GUILD_ID)).thenReturn(guild);
        AutoMod automod = mock(AutoMod.class);
        when(automod.canResolveLinks()).thenReturn(true);
        ModLogger modLogger = mock(ModLogger.class);
        
        Vortex vortex = mock(Vortex.class);
        when(vortex.getDatabase()).thenReturn(database);
        when(vortex.getWebConfig()).thenReturn(config);
        when(vortex.getShardManager()).thenReturn(shards);
        when(vortex.getAutoMod()).thenReturn(automod);
        when(vortex.getModLogger()).thenReturn(modLogger);
        when(vortex.getCustomMessageService()).thenReturn(new CustomMessageService(database.customMessages, database.toggles));
        when(vortex.getForumSupportService()).thenReturn(new ForumSupportService(database.forumSupports));
        when(vortex.getLevelSettingsService()).thenReturn(new LevelSettingsService(database.levels));
        Messages messages = new Messages();
        when(vortex.getMessageCatalog()).thenReturn(messages);
        when(vortex.getDefaultLanguage()).thenReturn(Language.ofCode("ja"));
        when(vortex.localizer(any())).thenAnswer(call -> 
        {
            Language chosen = database.settings.getSettings(guild).getLanguage();
            return new Localizer(messages, chosen == null ? Language.ofCode("ja") : chosen);
        });
        GuildConfigService guildConfig = new GuildConfigService(vortex);
        when(vortex.getGuildConfigService()).thenReturn(guildConfig);
        return vortex;
    }
    
    /** ロール・テキストチャンネル・フォーラムが1つずつあり、Botと編集者が全部の権限を持つサーバー */
    private static Guild guild()
    {
        Guild guild = mock(Guild.class);
        when(guild.getId()).thenReturn(GUILD_ID);
        when(guild.getIdLong()).thenReturn(Long.parseLong(GUILD_ID));
        when(guild.getName()).thenReturn("テストサーバー");
        SelfMember bot = withAllPermissions(mock(SelfMember.class));
        when(guild.getSelfMember()).thenReturn(bot);
        Member editor = withAllPermissions(mock(Member.class));
        when(guild.getMemberById(USER_ID)).thenReturn(editor);
        
        Role role = mock(Role.class, RETURNS_DEEP_STUBS);
        when(role.getId()).thenReturn(ROLE_ID);
        when(role.getIdLong()).thenReturn(Long.parseLong(ROLE_ID));
        when(role.getName()).thenReturn("ロール");
        when(role.getGuild()).thenReturn(guild);
        when(role.getColors().getPrimary()).thenReturn(null);
        Role everyone = mock(Role.class);
        when(everyone.getIdLong()).thenReturn(Long.parseLong(GUILD_ID));
        when(guild.getPublicRole()).thenReturn(everyone);
        when(guild.getRoles()).thenReturn(List.of(role));
        when(bot.canInteract(role)).thenReturn(true);
        when(guild.getRoleById(ROLE_ID)).thenReturn(role);
        when(guild.getRoleById(Long.parseLong(ROLE_ID))).thenReturn(role);
        
        TextChannel channel = mock(TextChannel.class);
        when(channel.getId()).thenReturn(CHANNEL_ID);
        when(channel.getIdLong()).thenReturn(Long.parseLong(CHANNEL_ID));
        when(channel.getName()).thenReturn("チャンネル");
        when(channel.getType()).thenReturn(ChannelType.TEXT);
        when(channel.getGuild()).thenReturn(guild);
        when(guild.getChannels()).thenReturn(List.of(channel));
        when(guild.getTextChannelById(CHANNEL_ID)).thenReturn(channel);
        when(guild.getTextChannelById(Long.parseLong(CHANNEL_ID))).thenReturn(channel);
        when(guild.getGuildChannelById(CHANNEL_ID)).thenReturn(channel);
        when(guild.getGuildChannelById(Long.parseLong(CHANNEL_ID))).thenReturn(channel);
        ForumChannel forum = forum(guild);
        when(guild.getForumChannels()).thenReturn(List.of(forum));
        when(guild.getForumChannelById(Long.parseLong(FORUM_ID))).thenReturn(forum);
        return guild;
    }
    
    private static ForumChannel forum(Guild guild)
    {
        ForumChannel forum = mock(ForumChannel.class);
        when(forum.getId()).thenReturn(FORUM_ID);
        when(forum.getIdLong()).thenReturn(Long.parseLong(FORUM_ID));
        when(forum.getName()).thenReturn("質問");
        when(forum.getGuild()).thenReturn(guild);
        List<ForumTag> tags = List.of(tag(OPENED_TAG_ID, "未確認"), tag(ANSWERED_TAG_ID, "対応中"), tag(RESOLVED_TAG_ID, "解決済み"), tag(PAPER_TAG_ID, "Paper系"));
        when(forum.getAvailableTags()).thenReturn(tags);
        tags.forEach(tag -> when(forum.getAvailableTagById(tag.getIdLong())).thenReturn(tag));
        return forum;
    }
    
    private static ForumTag tag(String id, String name)
    {
        ForumTag tag = mock(ForumTag.class);
        when(tag.getId()).thenReturn(id);
        when(tag.getIdLong()).thenReturn(Long.parseLong(id));
        when(tag.getName()).thenReturn(name);
        return tag;
    }
    
    private static <M extends Member> M withAllPermissions(M member)
    {
        when(member.hasPermission(any(Permission[].class))).thenReturn(true);
        when(member.hasPermission(any(GuildChannel.class), any(Permission[].class))).thenReturn(true);
        return member;
    }
}
