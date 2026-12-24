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

import com.jagrosh.vortex.utils.KeyedExecutor;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import net.dv8tion.jda.api.entities.Member;
import okhttp3.HttpUrl;

/**
 * リンクの転送先の検査を、AutoModの処理を待たせずに進める。
 * 投稿するだけでBotから好きな宛先へ大量に接続させられないよう、サーバーごとの同時に接続する数と、1人あたりのリンクの数を制限する。
 */
class RedirectInspector
{
    private final static int LINK_WINDOW_SECONDS = 60;
    // 1人がLINK_WINDOW_SECONDSの間に検査させられるリンクの数。普通の投稿なら、1通に多くても10個ほど
    static final int MAX_LINKS_PER_SENDER = 30;
    // 1つのサーバーで同時に調べるメッセージの数
    static final int MAX_RUNNING_PER_GUILD = 4;
    // 1つのサーバーで順番待ちにできるメッセージの数。超えた分は調べない
    static final int MAX_WAITING_PER_GUILD = 100;
    
    private final RedirectResolver resolver;
    private final KeyedExecutor executor;
    private final RateWindow recentLinks = new RateWindow(TimeUnit.SECONDS.toMillis(LINK_WINDOW_SECONDS));
    
    RedirectInspector(RedirectResolver resolver, KeyedExecutor executor)
    {
        this.resolver = resolver;
        this.executor = executor;
    }
    
    /**
     * @param proxy プロキシの「ホスト名:ポート」
     * @throws IllegalArgumentException proxy の形が正しくないとき
     */
    static RedirectInspector through(String proxy)
    {
        KeyedExecutor executor = new KeyedExecutor(Executors.newCachedThreadPool(task -> new Thread(task, "redirect-inspector")), 
                MAX_RUNNING_PER_GUILD, MAX_WAITING_PER_GUILD);
        return new RedirectInspector(new RedirectResolver(parseProxy(proxy)), executor);
    }
    
    static InetSocketAddress parseProxy(String proxy)
    {
        HttpUrl url = HttpUrl.parse("http://" + proxy);
        if(url == null || !proxy.equals(url.host() + ":" + url.port()))
            throw new IllegalArgumentException("link-proxy must be written as host:port");
        // コンテナを作り直すとアドレスが変わるので、ここでは名前解決をせず、接続のたびに行わせる
        return InetSocketAddress.createUnresolved(url.host(), url.port());
    }
    
    /**
     * リンクを書かれている順に調べる。
     *
     * @param sender      リンクを書いた人
     * @param isViolation 転送されたリンクごとに、別のスレッドで呼ばれる。違反として処理したらtrueを返し、残りのリンクを調べずに終える
     */
    void inspect(Member sender, List<String> links, Predicate<RedirectChain> isViolation)
    {
        if(links.isEmpty())
            return;
        long guildId = sender.getGuild().getIdLong();
        int sentRecently = recentLinks.add(guildId + ":" + sender.getId(), System.currentTimeMillis(), links.size());
        int alreadySent = sentRecently - links.size();
        int allowed = Math.min(links.size(), MAX_LINKS_PER_SENDER - alreadySent);
        if(allowed <= 0)
            return;
        executor.execute(guildId, () -> 
        {
            for(String link: links.subList(0, allowed))
            {
                List<String> redirects = resolver.findRedirects(link);
                if(!redirects.isEmpty() && isViolation.test(new RedirectChain(link, redirects)))
                    return;
            }
        });
    }
}
