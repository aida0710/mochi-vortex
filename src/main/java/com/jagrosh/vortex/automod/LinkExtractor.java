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
package com.jagrosh.vortex.automod;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 本文から、Discordでリンクになる部分を取り出す。
 */
final class LinkExtractor
{
    // 「|」はURLに現れない文字で、スポイラー（||…||）の終わりの印になる
    private final static Pattern LINK = Pattern.compile("https?://[^\\s<>|]+", Pattern.CASE_INSENSITIVE);
    // リンクの直後に書かれた句読点と、太字（**）の印
    private final static String TRAILING_MARKS = ".,:;!\"']*。、！？」』）";
    // 取り消し線と下線の印。1文字だけなら、リンクの一部のことがある
    private final static List<String> TRAILING_PAIRS = List.of("~~", "__");
    
    private LinkExtractor() {}
    
    /**
     * @return 書かれている順の、重複の無いリンク
     */
    static List<String> linksIn(String text)
    {
        Set<String> links = new LinkedHashSet<>();
        Matcher matcher = LINK.matcher(text);
        int searchFrom = 0;
        while(matcher.find(searchFrom))
        {
            String link = beforeUnbalancedParenthesis(matcher.group());
            links.add(withoutTrailingMarks(link));
            // [文字](リンク) の後ろに、空白を挟まずに続くリンクも拾う
            searchFrom = matcher.start() + link.length();
        }
        return List.copyOf(links);
    }
    
    /**
     * [文字](リンク) や（リンク）の閉じ括弧で切る。リンクの中で開いた括弧（ウィキペディアの記事名など）を閉じるものは残す。
     */
    private static String beforeUnbalancedParenthesis(String link)
    {
        int depth = 0;
        for(int i = 0; i < link.length(); i++)
        {
            char character = link.charAt(i);
            if(character == '(')
                depth++;
            else if(character == ')' && --depth < 0)
                return link.substring(0, i);
        }
        return link;
    }
    
    /**
     * 正規表現の繰り返しで書くと、記号が数千個続く本文でスタックを使い切るので、後ろから1つずつ外す。
     */
    private static String withoutTrailingMarks(String link)
    {
        int end = link.length();
        while(end > 0)
        {
            int pairStart = end - 2;
            if(TRAILING_MARKS.indexOf(link.charAt(end - 1)) != -1)
                end--;
            else if(TRAILING_PAIRS.stream().anyMatch(pair -> link.startsWith(pair, pairStart)))
                end = pairStart;
            else
                break;
        }
        return link.substring(0, end);
    }
}
