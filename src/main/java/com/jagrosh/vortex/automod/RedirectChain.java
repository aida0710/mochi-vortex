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

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import okhttp3.HttpUrl;

/**
 * リンクと、そこから順にたどった転送先。
 *
 * @param link      メッセージなどに書かれていたリンク
 * @param redirects たどった順の転送先。転送されなければ空
 */
public record RedirectChain(String link, List<String> redirects)
{
    /**
     * @return 検査に使う、1行に1つずつ並べた転送先
     */
    String redirectText()
    {
        return String.join("\n", redirects);
    }
    
    /**
     * @return 転送先のうち、書かれていたリンクと別のサイトのもの。
     *         ログインページへの転送（?referrer=…）のように、同じサイトの中の転送で付く値を紹介コードと取り違えないために使う
     */
    String redirectTextOnOtherSites()
    {
        String linkSite = siteOf(link);
        return redirects.stream().filter(redirect -> !Objects.equals(siteOf(redirect), linkSite)).collect(Collectors.joining("\n"));
    }
    
    /**
     * @return 登録されたドメイン（www.example.co.jp なら example.co.jp）。IPアドレスなど、ドメインでなければホスト名
     */
    private static String siteOf(String url)
    {
        HttpUrl parsed = HttpUrl.parse(url);
        if(parsed == null)
            return null;
        String domain = parsed.topPrivateDomain();
        return domain == null ? parsed.host() : domain;
    }
}
