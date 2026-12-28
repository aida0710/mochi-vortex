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
package com.jagrosh.vortex.channelexport;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * アーカイブのHTMLに、メッセージの文字列を安全に書くための変換。
 * 本文、名前、ファイル名はどれも投稿した人が決めた文字列なので、必ずここを通してから書く。
 */
public class ArchiveHtml
{
    // リンクにするのは http と https だけ（javascript: などのURLをリンクにしない）
    private final static Pattern HTTP_URL = Pattern.compile("https?://[^\\s<>\"]+");
    
    public static String escape(String text)
    {
        StringBuilder escaped = new StringBuilder(text.length());
        for(int i = 0; i < text.length(); i++)
        {
            char character = text.charAt(i);
            switch(character)
            {
                case '&' -> escaped.append("&amp;");
                case '<' -> escaped.append("&lt;");
                case '>' -> escaped.append("&gt;");
                case '"' -> escaped.append("&quot;");
                case '\'' -> escaped.append("&#39;");
                default -> escaped.append(character);
            }
        }
        return escaped.toString();
    }
    
    /**
     * @return エスケープした文。文中のURLはリンクにする。改行と記法（**太字** など）は、書かれたまま残す
     */
    public static String escapeAndLink(String text)
    {
        StringBuilder html = new StringBuilder();
        Matcher url = HTTP_URL.matcher(text);
        int copiedUntil = 0;
        while(url.find())
        {
            html.append(escape(text.substring(copiedUntil, url.start()))).append(link(url.group(), url.group()));
            copiedUntil = url.end();
        }
        return html.append(escape(text.substring(copiedUntil))).toString();
    }
    
    /**
     * @param url http か https のURL
     */
    public static String link(String url, String text)
    {
        return "<a href=\"" + escape(url) + "\" target=\"_blank\" rel=\"noopener noreferrer\">" + escape(text) + "</a>";
    }
    
    /**
     * @return http か https のURLならtrue（埋め込みのタイトルのように、URLを別に持つ項目をリンクにしてよいかの判定）
     */
    public static boolean isHttpUrl(String url)
    {
        return url != null && HTTP_URL.matcher(url).matches();
    }
}
