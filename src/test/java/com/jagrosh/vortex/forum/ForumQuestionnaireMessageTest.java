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
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.utils.messages.MessageCreateData;
import org.junit.Test;
import static com.jagrosh.vortex.forum.ForumStandIn.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ForumQuestionnaireMessageTest
{
    private final Localizer japanese = new Localizer(new Messages(), Language.JAPANESE);
    private final ForumQuestionnaireMessage questionnaire = new ForumQuestionnaireMessage(QUESTIONNAIRE, japanese);
    
    @Test
    public void newMessageShowsEveryQuestionAsUnanswered()
    {
        MessageCreateData message = questionnaire.message(Map.of());
        assertEquals("質問者のサーバー環境", message.getEmbeds().get(0).getTitle());
        assertEquals(List.of("サーバーソフト: 未回答", "サーバーバージョン: 未回答"), fields(message));
        assertEquals("回答する", buttonLabel(message));
        assertEquals(Map.of(), ForumQuestionnaireMessage.answersIn(sent(message)));
    }
    
    @Test
    public void answersAreReadBackFromTheMessage()
    {
        Map<String,String> answers = Map.of(SOFTWARE, "Paper");
        MessageCreateData message = questionnaire.message(answers);
        assertEquals(List.of("サーバーソフト: `Paper`", "サーバーバージョン: 未回答"), fields(message));
        assertEquals("回答を変更", buttonLabel(message));
        assertEquals(answers, ForumQuestionnaireMessage.answersIn(sent(message)));
    }
    
    @Test
    public void answerCannotEndTheCodeFormatting()
    {
        MessageCreateData message = questionnaire.message(Map.of(SERVER_VERSION, "` [link](https://example.com) `"));
        assertEquals("サーバーバージョン: `' [link](https://example.com) '`", fields(message).get(1));
    }
    
    @Test
    public void unsetTitleBecomesTheDefaultTitle()
    {
        assertEquals("投稿者への質問", new ForumQuestionnaireMessage(QUESTIONNAIRE.withTitle(""), japanese).title());
    }
    
    private static List<String> fields(MessageCreateData message)
    {
        return message.getEmbeds().get(0).getFields().stream().map(field -> field.getName() + ": " + field.getValue()).collect(Collectors.toList());
    }
    
    private static String buttonLabel(MessageCreateData message)
    {
        return message.getComponentTree().findAll(Button.class).get(0).getLabel();
    }
    
    private static Message sent(MessageCreateData data)
    {
        List<MessageEmbed> embeds = data.getEmbeds();
        Message message = mock(Message.class);
        when(message.getEmbeds()).thenReturn(embeds);
        return message;
    }
}
