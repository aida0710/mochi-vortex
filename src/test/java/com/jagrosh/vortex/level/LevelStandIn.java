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
package com.jagrosh.vortex.level;

import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.database.Database;
import com.jagrosh.vortex.i18n.Language;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.i18n.Messages;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.SelfMember;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.requests.restaction.AuditableRestAction;
import net.dv8tion.jda.api.requests.restaction.MessageCreateAction;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * チャンネルが2つ（雑談、通知先）と、付与できるロールが2つあるサーバーの代役。データベースは本物を使う。
 */
public final class LevelStandIn implements AutoCloseable
{
    public final static long GUILD_ID = 100000000000000001L;
    public final static long CHAT_CHANNEL_ID = 200000000000000001L;
    public final static long NOTIFY_CHANNEL_ID = 200000000000000002L;
    public final static long REWARD_ROLE_ID = 300000000000000001L;
    public final static long HIGHER_REWARD_ROLE_ID = 300000000000000002L;
    public final static long MEMBER_ID = 400000000000000001L;
    
    public final Database database;
    public final LevelSettingsService service;
    public final Vortex vortex = mock(Vortex.class);
    public final Guild guild = mock(Guild.class);
    public final TextChannel chatChannel = channel(CHAT_CHANNEL_ID);
    public final TextChannel notifyChannel = channel(NOTIFY_CHANNEL_ID);
    public final MessageCreateAction notification = mock(MessageCreateAction.class, RETURNS_SELF);
    public final SelfMember bot = mock(SelfMember.class);
    public final Role rewardRole = role(REWARD_ROLE_ID);
    public final Role higherRewardRole = role(HIGHER_REWARD_ROLE_ID);
    public final Member member;
    /** {@link #member} が持っているロール。Botが付け外しすると変わる */
    public final List<Role> memberRoles = new ArrayList<>();
    /** falseにすると、Discordがロールの付与を断る */
    public boolean acceptsNewRoles = true;
    
    /**
     * @param databaseName メモリー上のデータベースの名前。並行して動くテストと重ならないようにする
     */
    public LevelStandIn(String databaseName) throws Exception
    {
        database = new Database("mem:" + databaseName, "sa", "");
        service = new LevelSettingsService(database.levels);
        when(guild.getIdLong()).thenReturn(GUILD_ID);
        when(guild.getName()).thenReturn("サーバー");
        when(guild.getSelfMember()).thenReturn(bot);
        when(bot.hasPermission(any(Permission[].class))).thenReturn(true);
        when(bot.hasPermission(any(GuildChannel.class), any(Permission[].class))).thenReturn(true);
        when(guild.addRoleToMember(any(), any())).then(call -> roleChange(() -> acceptsNewRoles && memberRoles.add(call.getArgument(1))));
        when(guild.removeRoleFromMember(any(), any())).then(call -> roleChange(() -> memberRoles.remove(call.<Role>getArgument(1))));
        when(notifyChannel.sendMessage(anyString())).thenReturn(notification);
        member = member(MEMBER_ID);
        when(member.getRoles()).thenReturn(memberRoles);
        when(vortex.getDatabase()).thenReturn(database);
        when(vortex.getLevelSettingsService()).thenReturn(service);
        when(vortex.localizer(any())).thenReturn(new Localizer(new Messages(), Language.JAPANESE));
    }
    
    private Role role(long id)
    {
        Role role = mock(Role.class);
        when(role.getIdLong()).thenReturn(id);
        when(guild.getRoleById(id)).thenReturn(role);
        when(bot.canInteract(role)).thenReturn(true);
        return role;
    }
    
    /**
     * @param change 送ると、すぐに行われる変更。断られたらfalseを返す
     */
    @SuppressWarnings("unchecked")
    private static AuditableRestAction<Void> roleChange(BooleanSupplier change)
    {
        AuditableRestAction<Void> action = mock(AuditableRestAction.class, RETURNS_SELF);
        doAnswer(call -> 
        {
            if(change.getAsBoolean())
                call.<Consumer<Void>>getArgument(0).accept(null);
            else
                call.<Consumer<Throwable>>getArgument(1).accept(new IllegalStateException("refused"));
            return null;
        }).when(action).queue(any(), any());
        return action;
    }
    
    private TextChannel channel(long id)
    {
        TextChannel channel = mock(TextChannel.class);
        when(channel.getIdLong()).thenReturn(id);
        when(guild.getTextChannelById(id)).thenReturn(channel);
        when(guild.getGuildChannelById(id)).thenReturn(channel);
        return channel;
    }
    
    /**
     * @return 全部のチャンネルを見られる、ロールを持たないメンバー
     */
    public Member member(long id)
    {
        User user = mock(User.class);
        when(user.getId()).thenReturn(Long.toString(id));
        when(user.getName()).thenReturn("user" + id);
        when(user.getAsMention()).thenReturn("<@" + id + ">");
        Member member = mock(Member.class);
        when(member.getIdLong()).thenReturn(id);
        when(member.getUser()).thenReturn(user);
        when(member.getGuild()).thenReturn(guild);
        when(member.getEffectiveName()).thenReturn("メンバー");
        when(member.getRoles()).thenReturn(List.of());
        when(member.hasPermission(any(GuildChannel.class), any(Permission[].class))).thenReturn(true);
        when(guild.getMember(user)).thenReturn(member);
        when(guild.getMemberById(id)).thenReturn(member);
        return member;
    }
    
    public void save(LevelSettings settings)
    {
        service.replaceSettings(guild, member, settings);
    }
    
    public LevelSettings saved()
    {
        return service.settings(guild);
    }
    
    @Override
    public void close()
    {
        database.shutdown();
    }
}
