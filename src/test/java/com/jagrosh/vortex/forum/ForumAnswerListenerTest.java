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

import com.jagrosh.vortex.i18n.Language;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.i18n.Messages;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.components.Component;
import net.dv8tion.jda.api.components.selections.SelectOption;
import net.dv8tion.jda.api.components.selections.StringSelectMenu;
import net.dv8tion.jda.api.components.textinput.TextInput;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.interactions.modals.ModalMapping;
import net.dv8tion.jda.api.modals.Modal;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import static com.jagrosh.vortex.forum.ForumStandIn.*;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

public class ForumAnswerListenerTest
{
    private final static long POST_ID = 800000000000000001L;
    private final static long MESSAGE_ID = 900000000000000002L;
    
    private ForumStandIn discord;
    private ForumPostHandler handler;
    private ForumAnswerListener listener;
    
    @Before
    public void setUp() throws Exception
    {
        discord = new ForumStandIn("vortex-forum-answers");
        discord.service.replaceSupports(discord.guild, discord.staff, List.of(SUPPORT.withQuestionnaire(QUESTIONNAIRE)));
        discord.database.forumPosts.save(new ForumPost(GUILD_ID, FORUM_ID, POST_ID, POSTER_ID, 1L, OPENED, Instant.EPOCH.plusSeconds(1), false, false));
        handler = spy(new ForumPostHandler(discord.vortex, mock(ForumPostClient.class), Clock.systemUTC(), task -> {}));
        when(discord.vortex.getForumPostHandler()).thenReturn(handler);
        listener = new ForumAnswerListener(discord.vortex);
    }
    
    @After
    public void close()
    {
        discord.close();
    }
    
    @Test
    public void posterGetsAnInputForEveryQuestion()
    {
        Modal modal = openedModal(press(discord.poster, Map.of()));
        assertEquals("質問者のサーバー環境", modal.getTitle());
        StringSelectMenu software = modal.getComponentTree().findAll(StringSelectMenu.class).get(0);
        assertEquals(List.of("Paper", "Fabric"), software.getOptions().stream().map(SelectOption::getLabel).collect(Collectors.toList()));
        assertEquals(Boolean.FALSE, software.isRequired());
        TextInput version = modal.getComponentTree().findAll(TextInput.class).get(0);
        assertFalse(version.isRequired());
        assertNull(version.getValue());
    }
    
    @Test
    public void inputsStartWithTheCurrentAnswers()
    {
        Modal modal = openedModal(press(discord.poster, Map.of(SOFTWARE, "Fabric", SERVER_VERSION, "1.21.4")));
        List<String> selected = modal.getComponentTree().findAll(StringSelectMenu.class).get(0).getOptions().stream()
                .filter(SelectOption::isDefault).map(SelectOption::getValue).collect(Collectors.toList());
        assertEquals(List.of("Fabric"), selected);
        assertEquals("1.21.4", modal.getComponentTree().findAll(TextInput.class).get(0).getValue());
    }
    
    @Test
    public void answerThatIsNoLongerAChoiceIsNotSelected()
    {
        Modal modal = openedModal(press(discord.poster, Map.of(SOFTWARE, "Spigot")));
        assertTrue(modal.getComponentTree().findAll(StringSelectMenu.class).get(0).getOptions().stream().noneMatch(SelectOption::isDefault));
    }
    
    @Test
    public void onlyThePosterCanAnswer()
    {
        ButtonInteractionEvent event = press(discord.staff, Map.of());
        verify(event).reply(contains("投稿者のみ"));
        verify(event, never()).replyModal(any());
    }
    
    @Test
    public void buttonIsRefusedAfterTheQuestionsAreRemoved()
    {
        discord.service.replaceSupports(discord.guild, discord.staff, List.of(SUPPORT));
        verify(press(discord.poster, Map.of())).reply(contains("使用されていません"));
    }
    
    @Test
    public void onlyTheFilledInAnswersArePassed()
    {
        ModalInteractionEvent event = mock(ModalInteractionEvent.class, RETURNS_DEEP_STUBS);
        List<ModalMapping> values = List.of(selected(SOFTWARE, List.of()), typed(SERVER_VERSION, " 1.21.4 "));
        when(event.getModalId()).thenReturn(ForumButtonId.ANSWER);
        when(event.getChannelIdLong()).thenReturn(POST_ID);
        when(event.getGuild()).thenReturn(discord.guild);
        when(event.getMember()).thenReturn(discord.poster);
        when(event.getMessage().getIdLong()).thenReturn(MESSAGE_ID);
        when(event.getValues()).thenReturn(values);
        listener.onEvent(event);
        verify(handler).applyAnswers(eq(POST_ID), eq(new SubmittedAnswers(discord.poster, MESSAGE_ID, Map.of(SERVER_VERSION, "1.21.4"))), any());
    }
    
    /**
     * @param answers 押したボタンの付いたメッセージに載っている回答
     */
    private ButtonInteractionEvent press(Member member, Map<String,String> answers)
    {
        List<MessageEmbed> embeds = new ForumQuestionnaireMessage(QUESTIONNAIRE, new Localizer(new Messages(), Language.JAPANESE)).message(answers).getEmbeds();
        ButtonInteractionEvent event = mock(ButtonInteractionEvent.class, RETURNS_DEEP_STUBS);
        when(event.getComponentId()).thenReturn(ForumButtonId.ANSWER);
        when(event.getChannelIdLong()).thenReturn(POST_ID);
        when(event.getGuild()).thenReturn(discord.guild);
        when(event.getMember()).thenReturn(member);
        when(event.getMessage().getEmbeds()).thenReturn(embeds);
        listener.onEvent(event);
        verify(handler, never()).applyAnswers(anyLong(), any(), any());
        return event;
    }
    
    private static Modal openedModal(ButtonInteractionEvent event)
    {
        ArgumentCaptor<Modal> modal = ArgumentCaptor.forClass(Modal.class);
        verify(event).replyModal(modal.capture());
        return modal.getValue();
    }
    
    private static ModalMapping selected(String question, List<String> values)
    {
        ModalMapping mapping = mock(ModalMapping.class);
        when(mapping.getCustomId()).thenReturn(question);
        when(mapping.getType()).thenReturn(Component.Type.STRING_SELECT);
        when(mapping.getAsStringList()).thenReturn(values);
        return mapping;
    }
    
    private static ModalMapping typed(String question, String value)
    {
        ModalMapping mapping = mock(ModalMapping.class);
        when(mapping.getCustomId()).thenReturn(question);
        when(mapping.getType()).thenReturn(Component.Type.TEXT_INPUT);
        when(mapping.getAsString()).thenReturn(value);
        return mapping;
    }
}
