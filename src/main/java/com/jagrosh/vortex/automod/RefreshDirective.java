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

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 時間が経つと別のページへ移る指定（HTMLのmeta要素と、HTTPのRefreshヘッダー）から、移る先を読み取る。
 */
final class RefreshDirective
{
    // 検査を遅らせるために作られたHTMLでも時間がかからないよう、要素の長さに上限を付け、後戻りをしない形（*+ など）にする
    private final static Pattern META_ELEMENT = Pattern.compile("<meta\\b[^>]{0,4000}+>", Pattern.CASE_INSENSITIVE);
    private final static Pattern IS_REFRESH = Pattern.compile("\\bhttp-equiv\\s*+=\\s*+[\"']?+\\s*+refresh\\b", Pattern.CASE_INSENSITIVE);
    private final static Pattern CONTENT = Pattern.compile("\\bcontent\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')", Pattern.CASE_INSENSITIVE);
    // 「0; url=https://example.com/」の形。url= と引用符は省ける
    private final static Pattern DIRECTIVE = Pattern.compile("\\s*[\\d.]+\\s*[;,]\\s*(?:url\\s*=\\s*)?[\"']?([^\"'\\s]+)[\"']?\\s*", Pattern.CASE_INSENSITIVE);
    
    private RefreshDirective() {}
    
    /**
     * @return 移る先のURL（相対URLのこともある）。無ければnull
     */
    static String targetInHtml(String html)
    {
        Matcher element = META_ELEMENT.matcher(html);
        while(element.find())
        {
            if(!IS_REFRESH.matcher(element.group()).find())
                continue;
            Matcher content = CONTENT.matcher(element.group());
            if(!content.find())
                continue;
            String directive = content.group(1) == null ? content.group(2) : content.group(1);
            String target = targetIn(directive.replace("&amp;", "&"));
            if(target != null)
                return target;
        }
        return null;
    }
    
    /**
     * @param directive Refreshヘッダーの値、またはmeta要素のcontent。無ければnull
     * @return 移る先のURL（相対URLのこともある）。同じページを読み直すだけの指定ならnull
     */
    static String targetIn(String directive)
    {
        if(directive == null)
            return null;
        Matcher matcher = DIRECTIVE.matcher(directive);
        return matcher.matches() ? matcher.group(1) : null;
    }
}
