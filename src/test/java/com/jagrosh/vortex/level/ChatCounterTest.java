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

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.MessageType;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.entities.channel.unions.GuildMessageChannelUnion;
import net.dv8tion.jda.api.entities.channel.unions.IThreadContainerUnion;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static com.jagrosh.vortex.level.LevelStandIn.*;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

public class ChatCounterTest
{
    private final static OffsetDateTime START = OffsetDateTime.parse("2026-01-01T00:00:00Z");
    private final static int CHATS_PER_LEVEL = 2;
    private final static LevelSettings SETTINGS = LevelSettings.UNSET.withEnabled(true).withFormula(new LevelFormula(0, CHATS_PER_LEVEL));
    private final static List<LevelReward> TWO_REWARDS = List.of(new LevelReward(1, REWARD_ROLE_ID), new LevelReward(2, HIGHER_REWARD_ROLE_ID));
    
    private LevelStandIn discord;
    private ChatCounter counter;
    
    @Before
    public void setUp() throws Exception
    {
        discord = new LevelStandIn("vortex-chat-counter");
        counter = new ChatCounter(discord.vortex);
    }
    
    @After
    public void close()
    {
        discord.close();
    }
    
    @Test
    public void everyChatIsCountedWithoutACooldown()
    {
        discord.save(SETTINGS);
        chat(0);
        chat(0);
        chat(1);
        assertEquals(3, exp());
    }
    
    @Test
    public void chatDuringTheCooldownIsNotCounted()
    {
        discord.save(SETTINGS.withCooldownSeconds(30));
        chat(0);
        chat(29);
        chat(30);
        chat(59);
        assertEquals(2, exp());
    }
    
    @Test
    public void chatIsNotCountedWhileOff()
    {
        discord.save(SETTINGS);
        chat(0);
        discord.save(SETTINGS.withEnabled(false));
        chat(1);
        assertEquals(1, exp());
    }
    
    @Test
    public void chatInAnExcludedChannelAndItsThreadsIsNotCounted()
    {
        discord.save(SETTINGS.withExcludedChannels(List.of(CHAT_CHANNEL_ID)));
        chat(0);
        counter.onMessage(message(threadOf(CHAT_CHANNEL_ID), 1));
        counter.onMessage(message(threadOf(NOTIFY_CHANNEL_ID), 2));
        assertEquals(1, exp());
    }
    
    @Test
    public void levelUpIsAnnouncedOnceAndNotifiesOnlyTheMember()
    {
        discord.save(SETTINGS.withNotification(new LevelUpNotification(NOTIFY_CHANNEL_ID, "@everyone {mention} {level} {exp}")));
        chat(0);
        verify(discord.notifyChannel, never()).sendMessage(anyString());
        chat(1);
        chat(2);
        verify(discord.notifyChannel).sendMessage("@everyone <@" + MEMBER_ID + "> 1 2");
        verify(discord.notification).setAllowedMentions(Set.of());
        verify(discord.notification).mentionUsers(MEMBER_ID);
    }
    
    @Test
    public void rewardIsGivenToMembersWhoAlreadyReachedTheLevel()
    {
        discord.save(SETTINGS);
        chat(0);
        chat(1);
        discord.save(SETTINGS.withRewards(List.of(new LevelReward(1, REWARD_ROLE_ID))));
        chat(2);
        verify(discord.guild).addRoleToMember(discord.member, discord.rewardRole);
        chat(3);
        verify(discord.guild).addRoleToMember(any(), any());
    }
    
    @Test
    public void previousRolesAreKeptUnlessTheSettingIsOn()
    {
        discord.save(SETTINGS.withRewards(TWO_REWARDS));
        chatForLevels(2);
        assertEquals(List.of(discord.rewardRole, discord.higherRewardRole), discord.memberRoles);
        discord.save(SETTINGS.withRewards(TWO_REWARDS).withRemovesPreviousRewards(true));
        chat(10);
        assertEquals(List.of(discord.higherRewardRole), discord.memberRoles);
    }
    
    @Test
    public void previousRoleIsReplacedWhenTheNextOneIsGiven()
    {
        discord.save(SETTINGS.withRewards(TWO_REWARDS).withRemovesPreviousRewards(true));
        chatForLevels(1);
        assertEquals(List.of(discord.rewardRole), discord.memberRoles);
        chatForLevels(1);
        assertEquals(List.of(discord.higherRewardRole), discord.memberRoles);
    }
    
    @Test
    public void previousRoleIsKeptWhenTheNextOneCannotBeGiven()
    {
        discord.save(SETTINGS.withRewards(TWO_REWARDS).withRemovesPreviousRewards(true));
        chatForLevels(1);
        discord.acceptsNewRoles = false;
        chatForLevels(1);
        discord.acceptsNewRoles = true;
        when(discord.bot.canInteract(discord.higherRewardRole)).thenReturn(false);
        chat(10);
        assertEquals(List.of(discord.rewardRole), discord.memberRoles);
    }
    
    private void chatForLevels(int levels)
    {
        for(int count = 0; count < levels * CHATS_PER_LEVEL; count++)
            chat(count);
    }
    
    private void chat(int secondsAfterStart)
    {
        GuildMessageChannelUnion channel = mock(GuildMessageChannelUnion.class);
        when(channel.getIdLong()).thenReturn(CHAT_CHANNEL_ID);
        counter.onMessage(message(channel, secondsAfterStart));
    }
    
    private static GuildMessageChannelUnion threadOf(long channelId)
    {
        IThreadContainerUnion parent = mock(IThreadContainerUnion.class);
        when(parent.getIdLong()).thenReturn(channelId);
        GuildMessageChannelUnion thread = mock(GuildMessageChannelUnion.class, withSettings().extraInterfaces(ThreadChannel.class));
        when(((ThreadChannel) thread).getParentChannel()).thenReturn(parent);
        return thread;
    }
    
    private Message message(GuildMessageChannelUnion channel, int secondsAfterStart)
    {
        Message message = mock(Message.class);
        when(message.getGuild()).thenReturn(discord.guild);
        when(message.getGuildChannel()).thenReturn(channel);
        when(message.getMember()).thenReturn(discord.member);
        when(message.getType()).thenReturn(MessageType.DEFAULT);
        when(message.getTimeCreated()).thenReturn(START.plusSeconds(secondsAfterStart));
        return message;
    }
    
    private long exp()
    {
        return discord.database.memberExp.findAllByExpDescending(GUILD_ID).stream().mapToLong(row -> row.exp()).sum();
    }
}
