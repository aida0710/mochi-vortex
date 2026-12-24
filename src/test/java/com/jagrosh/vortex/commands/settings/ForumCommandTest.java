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

import com.jagrosh.vortex.forum.ForumButtonStyle;
import com.jagrosh.vortex.forum.ForumFlow;
import com.jagrosh.vortex.forum.ForumNotifications;
import com.jagrosh.vortex.forum.ForumQuestion;
import com.jagrosh.vortex.forum.ForumQuestionnaire;
import com.jagrosh.vortex.forum.ForumStandIn;
import com.jagrosh.vortex.forum.ForumStatus;
import com.jagrosh.vortex.forum.ForumSupport;
import java.util.List;
import java.util.Map;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.unions.GuildChannelUnion;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.requests.restaction.interactions.ReplyCallbackAction;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static com.jagrosh.vortex.forum.ForumStandIn.*;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.*;

public class ForumCommandTest
{
    private ForumStandIn discord;
    
    @Before
    public void setUp() throws Exception
    {
        discord = new ForumStandIn("vortex-forum-command");
    }
    
    @After
    public void close()
    {
        discord.close();
    }
    
    /** docs/forums.md の設定例と同じ順に実行する */
    @Test
    public void forumIsSetUpOneCommandAtATime()
    {
        setUpForum();
        assertEquals(new ForumSupport(FORUM_ID, true, List.of(STAFF_ROLE_ID), 
                new ForumNotifications(NOTIFY_CHANNEL_ID, DIGEST_HOUR), List.of(
                new ForumStatus(OPENED, ForumButtonStyle.SECONDARY, false, false), 
                new ForumStatus(ANSWERED, ForumButtonStyle.PRIMARY, false, false), 
                new ForumStatus(RESOLVED, ForumButtonStyle.SUCCESS, false, false), 
                new ForumStatus(ACCEPTED, ForumButtonStyle.DANGER, true, true)), 
                new ForumFlow(OPENED, ANSWERED, RESOLVED, INACTIVE_DAYS, true), ForumQuestionnaire.NONE), saved());
    }
    
    @Test
    public void statusCommandChangesOnlyTheGivenItems()
    {
        setUpForum();
        run("status", Map.of("tag", "採用", "notify", false));
        assertEquals(new ForumStatus(ACCEPTED, ForumButtonStyle.DANGER, true, false), saved().status(ACCEPTED));
        assertEquals(4, saved().statuses().size());
    }
    
    @Test
    public void flowCommandChangesOnlyTheGivenItems()
    {
        setUpForum();
        run("flow", Map.of("opened", "none", "inactivedays", 7));
        assertEquals(new ForumFlow(ForumSupport.NO_STATUS, ANSWERED, RESOLVED, 7, true), saved().flow());
    }
    
    @Test
    public void removedStatusIsAlsoRemovedFromTheFlow()
    {
        setUpForum();
        run("removestatus", Map.of("tag", "未確認"));
        assertNull(saved().status(OPENED));
        assertEquals(new ForumFlow(ForumSupport.NO_STATUS, ANSWERED, RESOLVED, INACTIVE_DAYS, true), saved().flow());
    }
    
    @Test
    public void removingTheNotificationChannelAlsoStopsTheDigest()
    {
        setUpForum();
        run("notify", Map.of());
        assertEquals(ForumNotifications.NONE, saved().notifications());
        verify(run("digest", Map.of("hour", DIGEST_HOUR))).reply(contains("通知先を指定してください"));
    }
    
    @Test
    public void questionsAreAddedChangedAndRemoved()
    {
        run("question", Map.of("question", "サーバーソフト", "choices", "Paper"));
        run("question", Map.of("question", "サーバーバージョン"));
        run("question", Map.of("question", "サーバーソフト", "choices", "Paper, Fabric,"));
        run("questiontitle", Map.of("title", "質問者のサーバー環境"));
        assertEquals(QUESTIONNAIRE, saved().questionnaire());
        run("removequestion", Map.of("question", "サーバーソフト"));
        run("questiontitle", Map.of());
        assertEquals(new ForumQuestionnaire("", List.of(new ForumQuestion("サーバーバージョン", List.of()))), saved().questionnaire());
    }
    
    @Test
    public void unknownQuestionIsRefusedWithTheCurrentQuestions()
    {
        run("question", Map.of("question", "サーバーソフト"));
        verify(run("removequestion", Map.of("question", "サーバー"))).reply(contains("登録済みの質問: サーバーソフト"));
    }
    
    @Test
    public void unknownTagIsRefusedWithTheAvailableNames()
    {
        SlashCommandInteractionEvent event = run("status", Map.of("tag", "存在しない"));
        verify(event).reply(contains("未確認 / 対応中"));
        assertEquals(ForumSupport.unset(FORUM_ID), saved());
    }
    
    private void setUpForum()
    {
        run("status", Map.of("tag", "未確認"));
        run("status", Map.of("tag", "対応中", "color", "primary"));
        run("status", Map.of("tag", "解決済み", "color", "success"));
        run("status", Map.of("tag", "採用", "color", "danger", "reason", true, "notify", true));
        run("addrole", Map.of("role", STAFF_ROLE_ID));
        run("notify", Map.of("channel", NOTIFY_CHANNEL_ID));
        run("digest", Map.of("hour", DIGEST_HOUR));
        run("flow", Map.of("opened", "未確認", "replied", "対応中", "resolved", "解決済み", "inactivedays", INACTIVE_DAYS, "reopen", true));
        run("on", Map.of());
    }
    
    private ForumSupport saved()
    {
        return discord.service.support(discord.forum);
    }
    
    /**
     * @param options 引数の名前から値への対応。forum は、いつも同じフォーラムを渡す
     */
    private SlashCommandInteractionEvent run(String subcommand, Map<String,Object> options)
    {
        // 値の取り出し方を渡す getOption は、JDAの実装をそのまま使う
        SlashCommandInteractionEvent event = mock(SlashCommandInteractionEvent.class, call -> 
                call.getMethod().getName().equals("getOption") && call.getArguments().length > 1 ? call.callRealMethod() : RETURNS_DEFAULTS.answer(call));
        ReplyCallbackAction reply = mock(ReplyCallbackAction.class, RETURNS_SELF);
        when(event.reply(anyString())).thenReturn(reply);
        when(event.getSubcommandName()).thenReturn(subcommand);
        when(event.getGuild()).thenReturn(discord.guild);
        when(event.getMember()).thenReturn(discord.staff);
        OptionMapping forum = forumOption();
        when(event.getOption("forum")).thenReturn(forum);
        options.forEach((name, value) -> 
        {
            OptionMapping option = option(value);
            when(event.getOption(name)).thenReturn(option);
        });
        new ForumCommand(discord.vortex).execute(event);
        return event;
    }
    
    private OptionMapping forumOption()
    {
        GuildChannelUnion channel = mock(GuildChannelUnion.class);
        when(channel.asForumChannel()).thenReturn(discord.forum);
        OptionMapping option = mock(OptionMapping.class);
        when(option.getAsChannel()).thenReturn(channel);
        return option;
    }
    
    private static OptionMapping option(Object value)
    {
        OptionMapping option = mock(OptionMapping.class);
        if(value instanceof Long id)
        {
            Role role = mock(Role.class);
            GuildChannelUnion channel = mock(GuildChannelUnion.class);
            when(role.getIdLong()).thenReturn(id);
            when(channel.getIdLong()).thenReturn(id);
            when(option.getAsRole()).thenReturn(role);
            when(option.getAsChannel()).thenReturn(channel);
        }
        else if(value instanceof Integer number)
            when(option.getAsInt()).thenReturn(number);
        else if(value instanceof Boolean flag)
            when(option.getAsBoolean()).thenReturn(flag);
        else
            when(option.getAsString()).thenReturn((String) value);
        return option;
    }
}
