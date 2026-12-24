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

import java.util.List;
import net.dv8tion.jda.api.modals.Modal;

/**
 * 投稿されたときに、投稿者に回答してもらう質問のまとまり。
 *
 * @param title     質問のメッセージの見出し。空なら標準の見出しを使う
 * @param questions 質問。空なら、質問のメッセージを送らない
 */
public record ForumQuestionnaire(String title, List<ForumQuestion> questions)
{
    // Discordの入力画面の上限。全部の質問に、1つの画面で回答してもらう
    public final static int MAX_TITLE_LENGTH = Modal.MAX_TITLE_LENGTH;
    public final static int MAX_QUESTIONS = Modal.MAX_COMPONENTS;
    
    public final static ForumQuestionnaire NONE = new ForumQuestionnaire("", List.of());
    
    public boolean hasQuestions()
    {
        return !questions.isEmpty();
    }
    
    public ForumQuestionnaire withTitle(String newTitle)
    {
        return new ForumQuestionnaire(newTitle, questions);
    }
    
    public ForumQuestionnaire withQuestions(List<ForumQuestion> newQuestions)
    {
        return new ForumQuestionnaire(title, newQuestions);
    }
}
