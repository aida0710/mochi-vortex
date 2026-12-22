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
package com.jagrosh.vortex.automod;

import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.custommessage.CustomMessageDispatcher;
import com.jagrosh.vortex.database.Database;
import com.jagrosh.vortex.i18n.Language;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.i18n.Messages;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.function.Consumer;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.audit.AuditLogChange;
import net.dv8tion.jda.api.audit.AuditLogEntry;
import net.dv8tion.jda.api.audit.AuditLogKey;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.MessageType;
import net.dv8tion.jda.api.entities.SelfMember;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.entities.channel.unions.GuildMessageChannelUnion;
import net.dv8tion.jda.api.events.channel.update.ChannelUpdateNameEvent;
import net.dv8tion.jda.api.requests.restaction.pagination.AuditLogPaginationAction;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * AutoModが検査するDiscordのサーバーの代役。データベースは本物を使う。
 */
final class GuildStandIn implements AutoCloseable
{
    private final static long GUILD_ID = 100000000000000001L;
    
    final StrikeHandler strikes = mock(StrikeHandler.class);
    final CustomMessageDispatcher customMessages = mock(CustomMessageDispatcher.class);
    final Vortex vortex = mock(Vortex.class);
    final Guild guild = mock(Guild.class, RETURNS_DEEP_STUBS);
    final Database database;
    
    /**
     * @param databaseName メモリー上のデータベースの名前。並行して動くテストと重ならないようにする
     */
    GuildStandIn(String databaseName) throws Exception
    {
        database = new Database("mem:" + databaseName, "sa", "");
        when(guild.getIdLong()).thenReturn(GUILD_ID);
        when(guild.getId()).thenReturn(Long.toString(GUILD_ID));
        SelfMember bot = mock(SelfMember.class);
        when(bot.canInteract(any(Member.class))).thenReturn(true);
        when(guild.getSelfMember()).thenReturn(bot);
        when(vortex.getDatabase()).thenReturn(database);
        when(vortex.getStrikeHandler()).thenReturn(strikes);
        when(vortex.getCustomMessageDispatcher()).thenReturn(customMessages);
        when(vortex.localizer(any())).thenReturn(new Localizer(new Messages(), Language.ofCode("ja")));
    }
    
    /**
     * @return 権限を何も持たないメンバー
     */
    Member member(long id)
    {
        Member member = mock(Member.class, RETURNS_DEEP_STUBS);
        when(member.getIdLong()).thenReturn(id);
        when(member.getId()).thenReturn(Long.toString(id));
        when(member.getGuild()).thenReturn(guild);
        when(member.getRoles()).thenReturn(List.of());
        when(member.getTimeJoined()).thenReturn(OffsetDateTime.now().minusYears(1));
        return member;
    }
    
    /**
     * @return スレッド。フォーラムの投稿も同じ形で届く
     */
    ThreadChannel thread(long id, String name)
    {
        ThreadChannel thread = (ThreadChannel) mock(GuildMessageChannelUnion.class, 
                withSettings().extraInterfaces(ThreadChannel.class).defaultAnswer(RETURNS_DEEP_STUBS));
        when(thread.getGuild()).thenReturn(guild);
        when(thread.getIdLong()).thenReturn(id);
        when(thread.getName()).thenReturn(name);
        return thread;
    }
    
    Message message(Member sender, String content)
    {
        GuildMessageChannelUnion channel = mock(GuildMessageChannelUnion.class);
        when(channel.getGuild()).thenReturn(guild);
        Message message = mock(Message.class, RETURNS_DEEP_STUBS);
        when(message.getGuild()).thenReturn(guild);
        when(message.getGuildChannel()).thenReturn(channel);
        when(message.getMember()).thenReturn(sender);
        when(message.getContentRaw()).thenReturn(content);
        when(message.getType()).thenReturn(MessageType.DEFAULT);
        when(message.getTimeCreated()).thenReturn(OffsetDateTime.now());
        when(message.getMessageSnapshots()).thenReturn(List.of());
        when(message.getPoll()).thenReturn(null);
        return message;
    }
    
    Message messageIn(ThreadChannel thread, Member sender, String content)
    {
        Message message = message(sender, content);
        when(message.getGuildChannel()).thenReturn((GuildMessageChannelUnion) thread);
        return message;
    }
    
    /**
     * @return 名前を変えたときに、Discordがスレッドに送るお知らせ。本文は新しい名前で、送信者は名前を変えた人になる
     */
    Message renameNoticeIn(ThreadChannel thread, Member renamer)
    {
        Message notice = messageIn(thread, renamer, thread.getName());
        when(notice.getType()).thenReturn(MessageType.CHANNEL_NAME_CHANGE);
        // JDAは、削除できない種類のメッセージではこの例外を投げる
        when(notice.delete()).thenThrow(new IllegalStateException("Cannot delete messages of type CHANNEL_NAME_CHANGE"));
        return notice;
    }
    
    /**
     * @return テキストチャンネルでスレッドを作成したときに、Discordが親チャンネルに送るお知らせ。本文はスレッドの名前で、送信者は作成者になる
     */
    Message creationNotice(ThreadChannel thread, Member creator)
    {
        Message notice = message(creator, thread.getName());
        when(notice.getType()).thenReturn(MessageType.THREAD_CREATED);
        return notice;
    }
    
    void grantBotPermissions()
    {
        when(guild.getSelfMember().hasPermission(any(Permission[].class))).thenReturn(true);
        when(guild.getSelfMember().hasPermission(any(GuildChannel.class), any(Permission[].class))).thenReturn(true);
    }
    
    /**
     * 監査ログに、スレッドの名前を変えた人を残す。問い合わせには、その場で応答する。
     */
    void recordRenameInAuditLog(ThreadChannel thread, Member renamer)
    {
        long threadId = thread.getIdLong();
        long renamerId = renamer.getIdLong();
        AuditLogChange nameChange = mock(AuditLogChange.class);
        AuditLogEntry entry = mock(AuditLogEntry.class);
        when(entry.getTargetIdLong()).thenReturn(threadId);
        when(entry.getUserIdLong()).thenReturn(renamerId);
        when(entry.getChangeByKey(AuditLogKey.THREAD_NAME)).thenReturn(nameChange);
        when(guild.getMemberById(renamerId)).thenReturn(renamer);
        AuditLogPaginationAction auditLogs = mock(AuditLogPaginationAction.class, RETURNS_SELF);
        doAnswer(query -> 
        {
            query.<Consumer<List<AuditLogEntry>>>getArgument(0).accept(List.of(entry));
            return null;
        }).when(auditLogs).queue(any(), any());
        when(guild.retrieveAuditLogs()).thenReturn(auditLogs);
    }
    
    ChannelUpdateNameEvent renamed(ThreadChannel thread, String oldName)
    {
        ChannelUpdateNameEvent event = mock(ChannelUpdateNameEvent.class, RETURNS_DEEP_STUBS);
        when(event.getChannelType()).thenReturn(ChannelType.GUILD_PUBLIC_THREAD);
        when(event.getChannel().asThreadChannel()).thenReturn(thread);
        when(event.getOldValue()).thenReturn(oldName);
        return event;
    }
    
    @Override
    public void close()
    {
        database.shutdown();
    }
}
