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

import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import okhttp3.HttpUrl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * リンクの転送先の検査を、AutoModの処理を待たせずに進める。
 * 投稿するだけでBotから好きな宛先へ大量に接続させられないよう、同時に接続する数と、1人あたりのリンクの数を制限する。
 */
class RedirectInspector
{
    private final static Logger LOG = LoggerFactory.getLogger(RedirectInspector.class);
    
    // 同時に接続する数。応答の遅いリンクがいくつかあっても、ほかのメッセージの検査が進む程度
    private final static int THREADS = 16;
    // 順番待ちのメッセージの上限。超えた分は検査しない
    private final static int MAX_WAITING_MESSAGES = 500;
    private final static int LINK_WINDOW_SECONDS = 60;
    // 1人がLINK_WINDOW_SECONDSの間に検査させられるリンクの数。1通のメッセージに書けるリンクは、普通の投稿なら多くても10個ほど
    static final int MAX_LINKS_PER_SENDER = 60;
    
    private final RedirectResolver resolver;
    private final Executor executor;
    private final RateWindow recentLinks = new RateWindow(TimeUnit.SECONDS.toMillis(LINK_WINDOW_SECONDS));
    
    RedirectInspector(RedirectResolver resolver, Executor executor)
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
        ThreadPoolExecutor executor = new ThreadPoolExecutor(THREADS, THREADS, 1, TimeUnit.MINUTES, 
                new ArrayBlockingQueue<>(MAX_WAITING_MESSAGES), 
                task -> new Thread(task, "redirect-inspector"), 
                (task, full) -> LOG.warn("Too many links are waiting; skipped a message"));
        executor.allowCoreThreadTimeOut(true);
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
     * @param sender      サーバーと投稿者を合わせた、リンクを数える単位の名前
     * @param isViolation 転送されたリンクごとに、別のスレッドで呼ばれる。違反として処理したらtrueを返し、残りのリンクを調べずに終える
     */
    void inspect(String sender, List<String> links, Predicate<RedirectChain> isViolation)
    {
        if(links.isEmpty())
            return;
        int sentRecently = recentLinks.add(sender, System.currentTimeMillis(), links.size());
        int alreadySent = sentRecently - links.size();
        int allowed = Math.min(links.size(), MAX_LINKS_PER_SENDER - alreadySent);
        if(allowed <= 0)
            return;
        executor.execute(() -> 
        {
            try
            {
                for(String link: links.subList(0, allowed))
                {
                    List<String> redirects = resolver.findRedirects(link);
                    if(!redirects.isEmpty() && isViolation.test(new RedirectChain(link, redirects)))
                        return;
                }
            }
            catch(RuntimeException ex)
            {
                LOG.error("Failed to inspect the redirects of a link", ex);
            }
        });
    }
}
