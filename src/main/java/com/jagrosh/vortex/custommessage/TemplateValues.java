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

import com.jagrosh.vortex.utils.FormatUtil;
import java.util.EnumMap;
import java.util.Map;
import net.dv8tion.jda.api.utils.MarkdownSanitizer;

/**
 * 文面の変数に差し込む値。
 */
public class TemplateValues
{
    private final Map<TemplateVariable, String> values = new EnumMap<>(TemplateVariable.class);
    private final String unknownText;
    
    /**
     * @param unknownText 値が分からない変数に差し込む文（「不明」など）
     */
    public TemplateValues(String unknownText)
    {
        this.unknownText = unknownText;
    }
    
    /**
     * ユーザーやサーバーの名前のような、ほかの人が決めた文字列を入れる。書式やメンションとして解釈されないようにする。
     */
    public TemplateValues putName(TemplateVariable variable, String name)
    {
        return put(variable, FormatUtil.filterEveryone(MarkdownSanitizer.escape(name)));
    }
    
    /**
     * Botが組み立てた文字列（メンション、日時、数など）をそのまま入れる。
     */
    public TemplateValues put(TemplateVariable variable, Object value)
    {
        values.put(variable, value.toString());
        return this;
    }
    
    public String get(TemplateVariable variable)
    {
        return values.getOrDefault(variable, unknownText);
    }
}
