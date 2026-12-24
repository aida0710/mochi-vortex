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

import com.jagrosh.vortex.config.InvalidSettingException;
import java.util.List;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static com.jagrosh.vortex.level.LevelStandIn.*;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

public class LevelSettingsServiceTest
{
    private final static long UNKNOWN_ID = 999L;
    private final static LevelSettings SETTINGS = new LevelSettings(true, 30, new LevelFormula(5, 50), 
            new LevelUpNotification(NOTIFY_CHANNEL_ID, "{display_name}: {level}"), List.of(new LevelReward(5, REWARD_ROLE_ID)), true, List.of(CHAT_CHANNEL_ID));
    
    private LevelStandIn discord;
    
    @Before
    public void setUp() throws Exception
    {
        discord = new LevelStandIn("vortex-level-settings");
    }
    
    @After
    public void close()
    {
        discord.close();
    }
    
    @Test
    public void serverWithoutSettingsIsOff()
    {
        assertEquals(LevelSettings.UNSET, discord.saved());
    }
    
    @Test
    public void savedSettingsAreReadBack()
    {
        discord.save(SETTINGS);
        assertEquals(SETTINGS, discord.saved());
    }
    
    @Test
    public void deletedRolesAndChannelsAreLeftOut()
    {
        discord.save(SETTINGS);
        when(discord.guild.getRoleById(REWARD_ROLE_ID)).thenReturn(null);
        when(discord.guild.getTextChannelById(NOTIFY_CHANNEL_ID)).thenReturn(null);
        when(discord.guild.getGuildChannelById(CHAT_CHANNEL_ID)).thenReturn(null);
        assertEquals(SETTINGS.withRewards(List.of()).withExcludedChannels(List.of())
                .withNotification(SETTINGS.notification().withChannel(LevelUpNotification.NO_CHANNEL)), discord.saved());
    }
    
    @Test
    public void valuesThatCannotWorkAreRefused()
    {
        assertRefused("levelCooldown", SETTINGS.withCooldownSeconds(LevelSettings.MAX_COOLDOWN_SECONDS + 1));
        assertRefused("levelFormula", SETTINGS.withFormula(new LevelFormula(0, 0)));
        assertRefused("levelMessageVariable", SETTINGS.withNotification(new LevelUpNotification(NOTIFY_CHANNEL_ID, "{roles}")));
        assertRefused("entityMissing", SETTINGS.withNotification(SETTINGS.notification().withChannel(UNKNOWN_ID)));
        assertRefused("levelRewardLevel", SETTINGS.withRewards(List.of(new LevelReward(0, REWARD_ROLE_ID))));
        assertRefused("levelRewardDuplicate", SETTINGS.withRewards(List.of(new LevelReward(1, REWARD_ROLE_ID), new LevelReward(2, REWARD_ROLE_ID))));
        assertRefused("entityMissing", SETTINGS.withRewards(List.of(new LevelReward(1, UNKNOWN_ID))));
        assertRefused("entityMissing", SETTINGS.withExcludedChannels(List.of(UNKNOWN_ID)));
    }
    
    @Test
    public void rolesThatShouldNotBeGivenToEveryoneAreRefused()
    {
        when(discord.rewardRole.hasPermission(Permission.MANAGE_ROLES)).thenReturn(true);
        assertRefused("grantedRoleTooPowerful", SETTINGS);
        when(discord.bot.canInteract(discord.rewardRole)).thenReturn(false);
        assertRefused("grantedRoleAboveBot", SETTINGS);
    }
    
    @Test
    public void channelsTheEditorCannotSeeAreRefusedOnlyWhenAdded()
    {
        when(discord.member.hasPermission(eq((GuildChannel) discord.chatChannel), any(Permission[].class))).thenReturn(false);
        assertRefused("entityMissing", SETTINGS);
        when(discord.member.hasPermission(eq((GuildChannel) discord.chatChannel), any(Permission[].class))).thenReturn(true);
        discord.save(SETTINGS);
        when(discord.member.hasPermission(eq((GuildChannel) discord.chatChannel), any(Permission[].class))).thenReturn(false);
        discord.save(SETTINGS.withCooldownSeconds(0));
        assertEquals(SETTINGS.withCooldownSeconds(0), discord.saved());
    }
    
    private void assertRefused(String reason, LevelSettings settings)
    {
        LevelSettings before = discord.saved();
        InvalidSettingException refused = assertThrows(InvalidSettingException.class, () -> discord.save(settings));
        assertEquals(reason, refused.getMessage());
        assertEquals(before, discord.saved());
    }
}
