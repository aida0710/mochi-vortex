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
import java.util.Map;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.components.label.Label;
import net.dv8tion.jda.api.components.selections.SelectMenu;
import net.dv8tion.jda.api.components.selections.SelectOption;

/**
 * 投稿者への質問1つ。
 *
 * @param label   質問の文。同じフォーラムの中では重ならない
 * @param options 選択肢。空なら、文字の入力で回答してもらう
 * @param tagIds  選択肢から、回答に選ばれたときに投稿に付けるタグへの対応。タグを付けない選択肢は入っていない
 */
public record ForumQuestion(String label, List<String> options, Map<String,Long> tagIds)
{
    // Discordの入力画面の上限
    public final static int MAX_LABEL_LENGTH = Label.LABEL_MAX_LENGTH;
    public final static int MAX_OPTIONS = SelectMenu.OPTIONS_MAX_AMOUNT;
    public final static int MAX_OPTION_LENGTH = SelectOption.LABEL_MAX_LENGTH;
    
    /**
     * @param options 入力されたままの選択肢。改行で区切り、前後の空白と、空の選択肢は取り除く
     */
    public static ForumQuestion ofInput(String label, List<String> options)
    {
        return new ForumQuestion(label.trim(), options.stream().flatMap(String::lines).map(String::trim).filter(option -> !option.isEmpty())
                .collect(Collectors.toUnmodifiableList()), Map.of());
    }
    
    /**
     * @param newTagIds 選択肢ではない文字列の分は取り除く
     */
    public ForumQuestion withTags(Map<String,Long> newTagIds)
    {
        return new ForumQuestion(label, options, newTagIds.entrySet().stream().filter(tag -> options.contains(tag.getKey()))
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue)));
    }
}
