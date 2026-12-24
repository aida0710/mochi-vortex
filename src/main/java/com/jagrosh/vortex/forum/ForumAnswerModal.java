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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.components.Component;
import net.dv8tion.jda.api.components.label.Label;
import net.dv8tion.jda.api.components.label.LabelChildComponent;
import net.dv8tion.jda.api.components.selections.StringSelectMenu;
import net.dv8tion.jda.api.components.textinput.TextInput;
import net.dv8tion.jda.api.components.textinput.TextInputStyle;
import net.dv8tion.jda.api.interactions.modals.ModalMapping;
import net.dv8tion.jda.api.modals.Modal;

/**
 * 投稿者が質問に回答する入力画面。分かる質問だけに回答できるように、どの質問も必須にしない。
 * 入力欄のIDには質問の文を使う。入力しているあいだに設定が変わっても、別の質問の回答と取り違えない。
 */
public final class ForumAnswerModal
{
    // バージョンや短い説明を書け、質問のメッセージが長くなりすぎない長さ
    private final static int MAX_ANSWER_LENGTH = 100;
    
    private ForumAnswerModal() {}
    
    /**
     * @param answers いまの回答。入力欄に入れておく
     */
    public static Modal modal(String title, List<ForumQuestion> questions, Map<String,String> answers)
    {
        return Modal.create(ForumButtonId.ANSWER, title)
                .addComponents(questions.stream()
                        .map(question -> Label.of(question.label(), input(question, answers.get(question.label()))))
                        .collect(Collectors.toList()))
                .build();
    }
    
    /**
     * @param answer まだ回答していなければnull
     */
    private static LabelChildComponent input(ForumQuestion question, String answer)
    {
        if(question.options().isEmpty())
            return TextInput.create(question.label(), TextInputStyle.SHORT).setRequired(false).setMaxLength(MAX_ANSWER_LENGTH).setValue(answer).build();
        StringSelectMenu.Builder menu = StringSelectMenu.create(question.label()).setRequired(false).setMinValues(0);
        question.options().forEach(option -> menu.addOption(option, option));
        // 回答したあとに、選択肢が設定から削除されていることがある
        if(answer != null && question.options().contains(answer))
            menu.setDefaultValues(answer);
        return menu.build();
    }
    
    /**
     * @return 入力された回答。質問の文から回答への対応で、入力されなかった質問は入れない
     */
    public static Map<String,String> answers(List<ModalMapping> values)
    {
        Map<String,String> answers = new LinkedHashMap<>();
        for(ModalMapping value: values)
        {
            String answer = value.getType() == Component.Type.STRING_SELECT ? String.join("", value.getAsStringList()) : value.getAsString().trim();
            if(!answer.isEmpty())
                answers.put(value.getCustomId(), answer);
        }
        return answers;
    }
}
