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

import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ドメインの一覧。サブドメインは、一覧のドメインに含まれるものとして扱う。
 */
final class DomainList
{
    // 「discörd.com」のような、紛らわしい文字のドメインも一覧にある。日本語の文にすぐ続けて書かれたドメインも拾えるよう、かなや漢字は含めない。
    // 「.」で区切った形をグループの繰り返しで書くと、「a.a.a.…」のような長い文でスタックを使い切るので、文字の並びとして拾う
    private final static Pattern HOST = Pattern.compile("[\\p{IsLatin}0-9.-]++");
    private final static Pattern TRAILING_DOTS = Pattern.compile("(?<!\\.)\\.++$");
    
    private final Set<String> domains;
    
    /**
     * @param domains 小文字のドメイン
     */
    DomainList(Collection<String> domains)
    {
        this.domains = Set.copyOf(domains);
    }
    
    /**
     * @return 文のどこかに、一覧のドメインが書かれていればtrue。https:// の無いものも含む
     */
    boolean isAnyWrittenIn(String text)
    {
        Matcher written = HOST.matcher(text.toLowerCase(Locale.ROOT));
        while(written.find())
            if(contains(TRAILING_DOTS.matcher(written.group()).replaceFirst("")))
                return true;
        return false;
    }
    
    private boolean contains(String host)
    {
        String domain = host;
        while(!domains.contains(domain))
        {
            int dot = domain.indexOf('.');
            if(dot == -1)
                return false;
            domain = domain.substring(dot + 1);
        }
        return true;
    }
}
