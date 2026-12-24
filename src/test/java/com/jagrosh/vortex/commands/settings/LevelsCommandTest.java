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
package com.jagrosh.vortex.commands.settings;

import com.jagrosh.vortex.level.LevelFormula;
import com.jagrosh.vortex.level.LevelReward;
import com.jagrosh.vortex.level.LevelSettings;
import com.jagrosh.vortex.level.LevelStandIn;
import com.jagrosh.vortex.level.LevelUpNotification;
import java.util.List;
import java.util.Map;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.modals.ModalMapping;
import net.dv8tion.jda.api.requests.restaction.interactions.ReplyCallbackAction;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static com.jagrosh.vortex.level.LevelStandIn.*;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.*;

public class LevelsCommandTest
{
    private LevelStandIn discord;
    
    @Before
    public void setUp() throws Exception
    {
        discord = new LevelStandIn("vortex-levels-command");
    }
    
    @After
    public void close()
    {
        discord.close();
    }
    
    /** docs/levels.md の設定例と同じ順に実行する */
    @Test
    public void levelsAreSetUpOneCommandAtATime()
    {
        run("cooldown", Map.of("seconds", 30));
        run("formula", Map.of("square", 5, "linear", 50));
        run("notify", Map.of("channel", NOTIFY_CHANNEL_ID));
        run("addrole", Map.of("level", 5, "role", REWARD_ROLE_ID));
        run("previousroles", Map.of("remove", true));
        run("exclude", Map.of("channel", CHAT_CHANNEL_ID));
        run("on", Map.of());
        assertEquals(new LevelSettings(true, 30, new LevelFormula(5, 50), new LevelUpNotification(NOTIFY_CHANNEL_ID, LevelUpNotification.STANDARD_MESSAGE), 
                List.of(new LevelReward(5, REWARD_ROLE_ID)), true, List.of(CHAT_CHANNEL_ID)), discord.saved());
    }
    
    @Test
    public void formulaCommandChangesOnlyTheGivenNumbers()
    {
        run("formula", Map.of("linear", 100));
        assertEquals(new LevelFormula(LevelFormula.DEFAULT.squareCoefficient(), 100), discord.saved().formula());
    }
    
    @Test
    public void formulaThatNeverRequiresMoreExpIsRefused()
    {
        verify(run("formula", Map.of("square", 0))).reply(contains("両方を0にすることはできません"));
        assertEquals(LevelFormula.DEFAULT, discord.saved().formula());
    }
    
    @Test
    public void addedRolesAndChannelsCanBeChangedAndRemoved()
    {
        run("addrole", Map.of("level", 5, "role", REWARD_ROLE_ID));
        run("addrole", Map.of("level", 7, "role", REWARD_ROLE_ID));
        assertEquals(List.of(new LevelReward(7, REWARD_ROLE_ID)), discord.saved().rewards());
        run("removerole", Map.of("role", REWARD_ROLE_ID));
        run("exclude", Map.of("channel", CHAT_CHANNEL_ID));
        run("include", Map.of("channel", CHAT_CHANNEL_ID));
        assertEquals(LevelSettings.UNSET, discord.saved());
    }
    
    @Test
    public void emptyMessageGoesBackToTheStandardMessage()
    {
        submitMessage("おめでとう {mention}");
        assertEquals("おめでとう {mention}", discord.saved().notification().message());
        submitMessage("");
        assertEquals(LevelUpNotification.STANDARD_MESSAGE, discord.saved().notification().message());
    }
    
    private SlashCommandInteractionEvent run(String subcommand, Map<String,Object> options)
    {
        SlashCommandInteractionEvent event = SubcommandStandIn.event(discord.guild, discord.member, subcommand, options);
        new LevelsCommand(discord.vortex).execute(event);
        return event;
    }
    
    private void submitMessage(String message)
    {
        ModalInteractionEvent event = mock(ModalInteractionEvent.class);
        ReplyCallbackAction reply = mock(ReplyCallbackAction.class, RETURNS_SELF);
        ModalMapping input = mock(ModalMapping.class);
        when(input.getAsString()).thenReturn(message);
        when(event.getValue("template")).thenReturn(input);
        when(event.reply(anyString())).thenReturn(reply);
        when(event.getGuild()).thenReturn(discord.guild);
        when(event.getMember()).thenReturn(discord.member);
        new LevelsCommand(discord.vortex).onModal(event);
    }
}
