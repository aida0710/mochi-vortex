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
package com.jagrosh.vortex.forum;

import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.database.Database;
import com.jagrosh.vortex.i18n.Language;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.i18n.Messages;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.SelfMember;
import net.dv8tion.jda.api.entities.channel.concrete.ForumChannel;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.forums.ForumTag;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.sharding.ShardManager;
import net.dv8tion.jda.api.utils.cache.SnowflakeCacheView;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * フォーラムと通知先のチャンネルが1つずつあるサーバーの代役。データベースは本物を使う。
 */
public final class ForumStandIn implements AutoCloseable
{
    public final static long GUILD_ID = 100000000000000001L;
    public final static long NOTIFY_CHANNEL_ID = 200000000000000001L;
    public final static long STAFF_ROLE_ID = 300000000000000001L;
    public final static long POSTER_ID = 400000000000000001L;
    public final static long STAFF_ID = 400000000000000002L;
    public final static long FORUM_ID = 600000000000000001L;
    // フォーラムのタグ。VERSION と PAPER は、ステータスとして使わない
    public final static long OPENED = 700000000000000001L;
    public final static long ANSWERED = 700000000000000002L;
    public final static long RESOLVED = 700000000000000003L;
    public final static long ACCEPTED = 700000000000000004L;
    public final static long VERSION = 700000000000000005L;
    /** 投稿者が QUESTIONNAIRE に回答すると付くタグ */
    public final static long PAPER = 700000000000000006L;
    public final static int INACTIVE_DAYS = 3;
    public final static int DIGEST_HOUR = 9;
    
    public final static ForumFlow FLOW = new ForumFlow(OPENED, ANSWERED, RESOLVED, INACTIVE_DAYS, true);
    public final static ForumSupport SUPPORT = new ForumSupport(FORUM_ID, true, List.of(STAFF_ROLE_ID), 
            new ForumNotifications(NOTIFY_CHANNEL_ID, DIGEST_HOUR), List.of(
            new ForumStatus(OPENED, ForumButtonStyle.SECONDARY, false, false, false), 
            new ForumStatus(ANSWERED, ForumButtonStyle.PRIMARY, false, false, false), 
            new ForumStatus(ACCEPTED, ForumButtonStyle.DANGER, true, true, false), 
            new ForumStatus(RESOLVED, ForumButtonStyle.SUCCESS, false, false, false)), FLOW, ForumQuestionnaire.NONE);
    
    public final static String SOFTWARE = "サーバーソフト";
    public final static String SERVER_VERSION = "サーバーバージョン";
    public final static ForumQuestionnaire QUESTIONNAIRE = new ForumQuestionnaire("質問者のサーバー環境", List.of(
            new ForumQuestion(SOFTWARE, List.of("Paper", "Fabric"), Map.of("Paper", PAPER)), 
            new ForumQuestion(SERVER_VERSION, List.of(), Map.of())));
    
    public final Database database;
    public final ForumSupportService service;
    public final Vortex vortex = mock(Vortex.class);
    public final Guild guild = mock(Guild.class);
    public final ForumChannel forum = mock(ForumChannel.class);
    public final TextChannel notifyChannel = mock(TextChannel.class, RETURNS_DEEP_STUBS);
    public final SelfMember bot = mock(SelfMember.class);
    private final List<ForumTag> tags = new ArrayList<>();
    public final Member poster;
    public final Member staff;
    
    /**
     * @param databaseName メモリー上のデータベースの名前。並行して動くテストと重ならないようにする
     */
    public ForumStandIn(String databaseName) throws Exception
    {
        database = new Database("mem:" + databaseName, "sa", "");
        service = new ForumSupportService(database.forumSupports);
        Role staffRole = role(STAFF_ROLE_ID);
        Role everyone = role(GUILD_ID);
        when(guild.getIdLong()).thenReturn(GUILD_ID);
        when(guild.getId()).thenReturn(Long.toString(GUILD_ID));
        when(guild.getPublicRole()).thenReturn(everyone);
        when(guild.getRoleById(STAFF_ROLE_ID)).thenReturn(staffRole);
        when(guild.getRoleById(GUILD_ID)).thenReturn(everyone);
        when(guild.getTextChannelById(NOTIFY_CHANNEL_ID)).thenReturn(notifyChannel);
        when(guild.getForumChannels()).thenReturn(List.of(forum));
        when(guild.getForumChannelById(FORUM_ID)).thenReturn(forum);
        when(guild.getSelfMember()).thenReturn(bot);
        when(bot.hasPermission(any(GuildChannel.class), any(Permission[].class))).thenReturn(true);
        poster = member(POSTER_ID, List.of());
        staff = member(STAFF_ID, List.of(staffRole));
        prepareForum();
        prepareVortex();
    }
    
    private void prepareForum()
    {
        JDA jda = mock(JDA.class);
        when(forum.getGuild()).thenReturn(guild);
        when(forum.getJDA()).thenReturn(jda);
        when(forum.getIdLong()).thenReturn(FORUM_ID);
        when(forum.getName()).thenReturn("質問");
        when(forum.getAsMention()).thenReturn("<#" + FORUM_ID + ">");
        addTag(OPENED, "未確認");
        addTag(ANSWERED, "対応中");
        addTag(RESOLVED, "解決済み");
        addTag(ACCEPTED, "採用");
        addTag(VERSION, "1.21");
        addTag(PAPER, "Paper系");
    }
    
    private void prepareVortex()
    {
        ShardManager shards = mock(ShardManager.class);
        SnowflakeCacheView<Guild> guilds = mock(SnowflakeCacheView.class);
        doAnswer(call -> 
        {
            call.<Consumer<Guild>>getArgument(0).accept(guild);
            return null;
        }).when(guilds).forEach(any());
        when(shards.getGuildCache()).thenReturn(guilds);
        when(shards.getGuildById(GUILD_ID)).thenReturn(guild);
        when(vortex.getShardManager()).thenReturn(shards);
        when(vortex.getDatabase()).thenReturn(database);
        when(vortex.getForumSupportService()).thenReturn(service);
        when(vortex.localizer(any())).thenReturn(new Localizer(new Messages(), Language.JAPANESE));
    }
    
    public void addTag(long id, String name)
    {
        ForumTag tag = mock(ForumTag.class);
        when(tag.getIdLong()).thenReturn(id);
        when(tag.getName()).thenReturn(name);
        when(forum.getAvailableTagById(id)).thenReturn(tag);
        when(forum.getAvailableTagsByName(name, true)).thenReturn(List.of(tag));
        tags.add(tag);
        when(forum.getAvailableTags()).thenReturn(List.copyOf(tags));
    }
    
    /**
     * @return 全部のチャンネルを見られるメンバー
     */
    public Member member(long id, List<Role> roles)
    {
        Member member = mock(Member.class);
        when(member.getIdLong()).thenReturn(id);
        when(member.getAsMention()).thenReturn("<@" + id + ">");
        when(member.getRoles()).thenReturn(roles);
        when(member.hasPermission(any(GuildChannel.class), any(Permission[].class))).thenReturn(true);
        when(guild.getMemberById(id)).thenReturn(member);
        return member;
    }
    
    private static Role role(long id)
    {
        Role role = mock(Role.class);
        when(role.getIdLong()).thenReturn(id);
        return role;
    }
    
    @Override
    public void close()
    {
        database.shutdown();
    }
}
