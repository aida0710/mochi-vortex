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

import com.jagrosh.vortex.i18n.Localizer;
import java.util.LinkedHashMap;
import java.util.Map;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.utils.messages.MessageCreateBuilder;
import net.dv8tion.jda.api.utils.messages.MessageCreateData;

/**
 * 投稿者への質問と回答を載せるメッセージ。回答はデータベースに保存せず、このメッセージから読み取る。
 * 回答は、質問の文から回答への対応で表し、未回答の質問は入れない。
 */
public class ForumQuestionnaireMessage
{
    // 回答はコードとして表示する。メンション・リンク・書式が働かず、未回答の表示とも区別できる
    private final static String ANSWER_QUOTE = "`";
    
    private final ForumQuestionnaire questionnaire;
    private final Localizer t;
    
    public ForumQuestionnaireMessage(ForumQuestionnaire questionnaire, Localizer t)
    {
        this.questionnaire = questionnaire;
        this.t = t;
    }
    
    public MessageCreateData message(Map<String,String> answers)
    {
        EmbedBuilder embed = new EmbedBuilder()
                .setTitle(title())
                .setFooter(t.text("forum.questionnaire.posterOnly"));
        for(ForumQuestion question: questionnaire.questions())
        {
            String answer = answers.get(question.label());
            embed.addField(question.label(), answer == null ? t.text("forum.questionnaire.unanswered") : quote(answer), true);
        }
        Button answerButton = Button.primary(ForumButtonId.ANSWER, t.text(answers.isEmpty() ? "forum.button.answer" : "forum.button.changeAnswer"));
        return new MessageCreateBuilder()
                .setEmbeds(embed.build())
                .setComponents(ActionRow.of(answerButton))
                .build();
    }
    
    /**
     * @return 設定された見出し。無ければ標準の見出し
     */
    public String title()
    {
        return questionnaire.title().isEmpty() ? t.text("forum.questionnaire.title") : questionnaire.title();
    }
    
    private static String quote(String answer)
    {
        return ANSWER_QUOTE + answer.replace(ANSWER_QUOTE, "'") + ANSWER_QUOTE;
    }
    
    /**
     * @param message {@link #message} で作って送ったメッセージ
     */
    public static Map<String,String> answersIn(Message message)
    {
        Map<String,String> answers = new LinkedHashMap<>();
        for(MessageEmbed embed: message.getEmbeds())
            for(MessageEmbed.Field field: embed.getFields())
                if(field.getValue().startsWith(ANSWER_QUOTE))
                    answers.put(field.getName(), field.getValue().replace(ANSWER_QUOTE, ""));
        return answers;
    }
}
