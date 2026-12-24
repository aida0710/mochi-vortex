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

import com.jagrosh.vortex.config.InvalidSettingException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static com.jagrosh.vortex.forum.ForumStandIn.*;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

public class ForumSupportServiceTest
{
    private final static long UNKNOWN_ID = 999L;
    
    private ForumStandIn discord;
    private Member editor;
    
    @Before
    public void setUp() throws Exception
    {
        discord = new ForumStandIn("vortex-forum-support-service");
        editor = discord.staff;
    }
    
    @After
    public void close()
    {
        discord.close();
    }
    
    @Test
    public void savedSettingsAreReadBack()
    {
        save(SUPPORT);
        assertEquals(List.of(SUPPORT), discord.service.supports(discord.guild));
    }
    
    @Test
    public void forumWithoutSettingsIsOff()
    {
        assertEquals(List.of(ForumSupport.unset(FORUM_ID)), discord.service.supports(discord.guild));
    }
    
    @Test
    public void unfinishedSettingsCanBeSavedWhileOff()
    {
        ForumSupport unfinished = ForumSupport.unset(FORUM_ID).withStatuses(SUPPORT.statuses());
        save(unfinished);
        assertEquals(unfinished, discord.service.support(discord.forum));
    }
    
    @Test
    public void settingsThatCannotWorkAreRefusedWhenTurnedOn()
    {
        assertRefused("forumNoStatuses", SUPPORT.withStatuses(List.of()).withFlow(ForumFlow.MANUAL));
        assertRefused("forumNoStaffRoles", SUPPORT.withStaffRoles(List.of()));
        assertRefused("forumResolveStatuses", SUPPORT.withFlow(new ForumFlow(OPENED, ANSWERED, ForumSupport.NO_STATUS, INACTIVE_DAYS, false)));
        assertRefused("forumResolveStatuses", SUPPORT.withFlow(new ForumFlow(OPENED, ANSWERED, ANSWERED, 0, true)));
        when(discord.bot.hasPermission(eq((GuildChannel) discord.forum), any(Permission[].class))).thenReturn(false);
        assertRefused("forumPermissions", SUPPORT);
    }
    
    @Test
    public void valuesThatDoNotExistAreRefused()
    {
        assertRefused("forumMissing", ForumSupport.unset(UNKNOWN_ID));
        assertRefused("forumTagMissing", SUPPORT.withStatuses(List.of(new ForumStatus(UNKNOWN_ID, ForumButtonStyle.PRIMARY, false, false, false))));
        assertRefused("forumStatusDuplicate", SUPPORT.withStatuses(List.of(SUPPORT.statuses().get(0), SUPPORT.statuses().get(0))));
        assertRefused("forumFlowStatus", SUPPORT.withFlow(new ForumFlow(VERSION, ANSWERED, RESOLVED, INACTIVE_DAYS, true)));
        assertRefused("forumInactiveDays", SUPPORT.withFlow(new ForumFlow(OPENED, ANSWERED, RESOLVED, ForumFlow.MAX_INACTIVE_DAYS + 1, true)));
        assertRefused("entityMissing", SUPPORT.withStaffRoles(List.of(UNKNOWN_ID)));
        assertRefused("forumEveryoneRole", SUPPORT.withStaffRoles(List.of(GUILD_ID)));
        assertRefused("entityMissing", SUPPORT.withNotifications(SUPPORT.notifications().withChannel(UNKNOWN_ID)));
    }
    
    @Test
    public void questionsAtTheLimitsOfDiscordAreReadBack()
    {
        List<String> options = numbered(ForumQuestion.MAX_OPTIONS, ForumQuestion.MAX_OPTION_LENGTH);
        List<ForumQuestion> questions = numbered(ForumQuestionnaire.MAX_QUESTIONS, ForumQuestion.MAX_LABEL_LENGTH).stream()
                .map(label -> new ForumQuestion(label, options, options.stream().collect(Collectors.toMap(option -> option, option -> PAPER)))).collect(Collectors.toList());
        ForumSupport support = SUPPORT.withQuestionnaire(new ForumQuestionnaire("題".repeat(ForumQuestionnaire.MAX_TITLE_LENGTH), questions));
        save(support);
        assertEquals(support, discord.service.support(discord.forum));
    }
    
    @Test
    public void questionsDiscordCannotShowAreRefused()
    {
        assertRefused("forumQuestionnaireTitle", SUPPORT.withQuestionnaire(QUESTIONNAIRE.withTitle("題".repeat(ForumQuestionnaire.MAX_TITLE_LENGTH + 1))));
        assertRefused("forumTooManyQuestions", withQuestions(numbered(ForumQuestionnaire.MAX_QUESTIONS + 1, 2).stream()
                .map(label -> ForumQuestion.ofInput(label, List.of())).toArray(ForumQuestion[]::new)));
        assertRefused("forumQuestionDuplicate", withQuestions(ForumQuestion.ofInput(SOFTWARE, List.of()), ForumQuestion.ofInput(SOFTWARE, List.of("Paper"))));
        assertRefused("forumQuestionLabel", withQuestions(ForumQuestion.ofInput("", List.of())));
        assertRefused("forumQuestionLabel", withQuestions(ForumQuestion.ofInput("問".repeat(ForumQuestion.MAX_LABEL_LENGTH + 1), List.of())));
        assertRefused("forumQuestionOptions", withQuestions(ForumQuestion.ofInput(SOFTWARE, numbered(ForumQuestion.MAX_OPTIONS + 1, 2))));
        assertRefused("forumQuestionOptions", withQuestions(ForumQuestion.ofInput(SOFTWARE, List.of("選".repeat(ForumQuestion.MAX_OPTION_LENGTH + 1)))));
        assertRefused("forumOptionDuplicate", withQuestions(ForumQuestion.ofInput(SOFTWARE, List.of("Paper", "Paper"))));
    }
    
    @Test
    public void answerTagsThatCannotBeUsedAreRefused()
    {
        ForumQuestion question = ForumQuestion.ofInput(SOFTWARE, List.of("Paper"));
        assertRefused("forumTagMissing", withQuestions(question.withTags(Map.of("Paper", UNKNOWN_ID))));
        assertRefused("forumAnswerTagIsStatus", withQuestions(question.withTags(Map.of("Paper", ACCEPTED))));
    }
    
    private static ForumSupport withQuestions(ForumQuestion... questions)
    {
        return SUPPORT.withQuestionnaire(QUESTIONNAIRE.withQuestions(List.of(questions)));
    }
    
    /**
     * @return 番号で始まる、指定した長さの文字列。どれも重ならない
     */
    private static List<String> numbered(int count, int length)
    {
        return IntStream.range(0, count).mapToObj(i -> "%02d".formatted(i) + "字".repeat(length - 2)).collect(Collectors.toList());
    }
    
    @Test
    public void forumTheEditorCannotSeeIsRefused()
    {
        when(editor.hasPermission(eq((GuildChannel) discord.forum), any(Permission[].class))).thenReturn(false);
        assertRefused("forumMissing", SUPPORT);
    }
    
    @Test
    public void tagsAndRolesDeletedInDiscordAreLeftOut()
    {
        save(SUPPORT.withQuestionnaire(QUESTIONNAIRE));
        when(discord.forum.getAvailableTagById(RESOLVED)).thenReturn(null);
        when(discord.forum.getAvailableTagById(PAPER)).thenReturn(null);
        when(discord.guild.getRoleById(STAFF_ROLE_ID)).thenReturn(null);
        ForumSupport current = discord.service.support(discord.forum);
        assertNull(current.status(RESOLVED));
        assertEquals(new ForumFlow(OPENED, ANSWERED, ForumSupport.NO_STATUS, INACTIVE_DAYS, true), current.flow());
        assertEquals(List.of(), current.staffRoleIds());
        assertEquals(Set.of(), current.questionnaire().answerTagIds());
    }
    
    private void save(ForumSupport support)
    {
        discord.service.replaceSupports(discord.guild, editor, List.of(support));
    }
    
    private void assertRefused(String key, ForumSupport support)
    {
        InvalidSettingException refusal = assertThrows(InvalidSettingException.class, () -> save(support));
        assertEquals(key, refusal.getMessage());
        assertEquals(ForumSupport.unset(FORUM_ID), discord.service.support(discord.forum));
    }
}
