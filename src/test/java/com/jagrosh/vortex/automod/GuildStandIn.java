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
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.MessageType;
import net.dv8tion.jda.api.entities.SelfMember;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.entities.channel.unions.GuildMessageChannelUnion;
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
    
    @Override
    public void close()
    {
        database.shutdown();
    }
}
