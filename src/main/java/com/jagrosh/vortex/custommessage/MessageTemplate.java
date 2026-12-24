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
package com.jagrosh.vortex.custommessage;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.entities.Message;

/**
 * カスタムメッセージや、レベルアップの通知の文面。{user} のような変数と、Discordのメンション（@everyone、ロール、ユーザー）を含められる。
 */
public record MessageTemplate(String text)
{
    /** 保存できる文面の長さ。変数を展開した後も、Discordの上限（2000文字）に収まりやすい長さにする */
    public final static int MAX_LENGTH = 1500;
    
    private final static String ELLIPSIS = "…";
    private final static Pattern VARIABLE = Pattern.compile("\\{([a-z_]+)\\}");
    private final static Pattern EVERYONE = Pattern.compile("@(everyone|here)");
    // IDの桁数を限り、longに収まらない数字を拾わないようにする
    private final static Pattern ROLE_MENTION = Pattern.compile("<@&(\\d{17,19})>");
    private final static Pattern USER_MENTION = Pattern.compile("<@!?(\\d{17,19})>");
    
    /**
     * @return 文面にある、usable に入っていない変数（{user} の形）
     */
    public List<String> unusableVariables(Set<TemplateVariable> usable)
    {
        return VARIABLE.matcher(text).results()
                .filter(found -> !usable.contains(TemplateVariable.ofName(found.group(1))))
                .map(MatchResult::group)
                .distinct()
                .collect(Collectors.toList());
    }
    
    /**
     * 変数を値に置き換える。置き換えは1回だけで、値の中に変数の形の文字列（ユーザー名の {server} など）があっても展開しない。
     *
     * @return Discordに送れる長さに収めた文
     */
    public String render(TemplateValues values)
    {
        String rendered = replaceVariables(values::get);
        if(rendered.length() <= Message.MAX_CONTENT_LENGTH)
            return rendered;
        int end = Message.MAX_CONTENT_LENGTH - ELLIPSIS.length();
        // サロゲートペア（絵文字など）の途中で切らない
        if(Character.isHighSurrogate(rendered.charAt(end - 1)))
            end--;
        return rendered.substring(0, end) + ELLIPSIS;
    }
    
    private String replaceVariables(Function<TemplateVariable, String> valueOf)
    {
        return VARIABLE.matcher(text).replaceAll(found -> 
        {
            TemplateVariable variable = TemplateVariable.ofName(found.group(1));
            return Matcher.quoteReplacement(variable == null ? found.group() : valueOf.apply(variable));
        });
    }
    
    // ---- 通知してよい相手。差し込んだ値の中のメンションで通知しないよう、文面に書かれたものだけを数える
    
    public boolean mentionsEveryone()
    {
        return EVERYONE.matcher(text).find();
    }
    
    public Set<Long> mentionedRoleIds()
    {
        return idsIn(ROLE_MENTION, text);
    }
    
    /**
     * @return 文面に直接書かれたユーザーと、{mention} が指すユーザー
     */
    public Set<Long> mentionedUserIds(TemplateValues values)
    {
        return idsIn(USER_MENTION, replaceVariables(variable -> variable == TemplateVariable.MENTION ? values.get(variable) : variable.placeholder()));
    }
    
    private static Set<Long> idsIn(Pattern mention, String source)
    {
        return mention.matcher(source).results()
                .map(found -> Long.parseUnsignedLong(found.group(1)))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
