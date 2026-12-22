/*
 * Copyright 2018 John Grosh (john.a.grosh@gmail.com).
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

import com.jagrosh.vortex.utils.FixedCache;
import java.io.IOException;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import okhttp3.Call;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * リンクに接続して、転送先（HTTPのリダイレクトと、HTMLのmeta refresh）を順にたどる。JavaScriptでの転送はたどれない。
 * 投稿されたURLに接続するので、必ずプロキシを通す。内部のネットワークへの接続は、プロキシが断る（link-proxy/squid.conf）。
 *
 * @author John Grosh (john.a.grosh@gmail.com)
 */
class RedirectResolver
{
    private final static Logger LOG = LoggerFactory.getLogger(RedirectResolver.class);
    
    // ブラウザーがたどる回数（20回ほど）より少ないが、短縮URLを何重にも重ねたリンクには足りる
    private final static int MAX_REDIRECTS = 10;
    // 1つのリンクを、転送先まで含めてたどるのにかけてよい時間
    private final static Duration LINK_TIMEOUT = Duration.ofSeconds(15);
    // meta refreshはHTMLの先頭（head要素）に書くので、全体は読まない
    private final static long MAX_HTML_BYTES = 64 * 1024;
    // 転送先のURLを、違反の検査と控えに使う長さ。長いURLを大量に返すサイトで、メモリを使い切られないようにする
    private final static int MAX_URL_LENGTH = 2000;
    private final static String USER_AGENT = "Mozilla/5.0 (compatible; MochiVortex; +https://github.com/aida0710/mochi-vortex)";
    
    // 1件は最大でMAX_REDIRECTS×MAX_URL_LENGTH文字なので、全部が最大でも20MBほど
    private final static int CACHE_SIZE = 1000;
    // 短縮URLの転送先は、あとから変えられる。古い結果で見逃さないよう、長くは控えない
    private final static Duration CACHE_DURATION = Duration.ofMinutes(10);
    // 接続の失敗は一時的なことが多いので、連投で何度も接続しない程度だけ控える
    private final static Duration FAILURE_CACHE_DURATION = Duration.ofMinutes(1);
    
    private record CachedRedirects(List<String> redirects, long expiresAtNanos) {}
    
    private final FixedCache<String,CachedRedirects> cache = new FixedCache<>(CACHE_SIZE);
    private final OkHttpClient client;
    
    /**
     * @param proxyAddress HTTPプロキシのアドレス
     */
    RedirectResolver(InetSocketAddress proxyAddress)
    {
        this.client = new OkHttpClient.Builder()
                .proxy(new Proxy(Proxy.Type.HTTP, proxyAddress))
                .followRedirects(false)
                .followSslRedirects(false)
                .build();
    }
    
    /**
     * 接続が終わるまで待つので、専用のスレッドから呼ぶ。
     *
     * @return たどった順の転送先。途中で接続に失敗したら、それまでに分かったもの。長いURLは、MAX_URL_LENGTH文字までで切る
     */
    List<String> findRedirects(String link)
    {
        CachedRedirects cached = cache.get(link);
        if(cached != null && cached.expiresAtNanos() - System.nanoTime() > 0)
            return cached.redirects();
        
        List<String> redirects = new ArrayList<>();
        Duration cacheDuration = CACHE_DURATION;
        try
        {
            follow(link, redirects);
        }
        catch(ConnectException | UnknownHostException proxyUnreachable)
        {
            // 接続と名前解決の相手は、いつもプロキシ。リンク先に接続できないときは、プロキシがエラーの応答を返す
            LOG.warn("Could not connect to the link proxy: {}", proxyUnreachable.toString());
            cacheDuration = FAILURE_CACHE_DURATION;
        }
        catch(IOException unreachable)
        {
            LOG.debug("Could not follow a link: {}", unreachable.toString());
            cacheDuration = FAILURE_CACHE_DURATION;
        }
        List<String> found = List.copyOf(redirects);
        cache.put(link, new CachedRedirects(found, System.nanoTime() + cacheDuration.toNanos()));
        return found;
    }
    
    /**
     * @param redirects 見つけた転送先を足していくリスト。失敗しても、そこまでの分は残る
     */
    private void follow(String link, List<String> redirects) throws IOException
    {
        long deadlineNanos = System.nanoTime() + LINK_TIMEOUT.toNanos();
        Set<HttpUrl> visited = new HashSet<>();
        HttpUrl current = HttpUrl.parse(link);
        while(current != null && redirects.size() < MAX_REDIRECTS)
        {
            HttpUrl next = nextOf(current, deadlineNanos);
            if(next == null || next.equals(current) || !visited.add(next))
                return;
            String url = next.toString();
            redirects.add(url.substring(0, Math.min(url.length(), MAX_URL_LENGTH)));
            current = next;
        }
    }
    
    /**
     * @return 次の転送先。転送されない、または転送先がWebページでなければnull
     */
    private HttpUrl nextOf(HttpUrl url, long deadlineNanos) throws IOException
    {
        Request request = new Request.Builder().url(url).header("User-Agent", USER_AGENT).build();
        Call call = client.newCall(request);
        // 0は「無制限」の意味になるので、期限を過ぎていても1ナノ秒は残す
        call.timeout().timeout(Math.max(1, deadlineNanos - System.nanoTime()), TimeUnit.NANOSECONDS);
        try(Response response = call.execute())
        {
            String target = response.isRedirect() ? response.header("Location") : RefreshDirective.targetIn(response.header("Refresh"));
            if(target == null && isHtml(response))
                target = RefreshDirective.targetInHtml(response.peekBody(MAX_HTML_BYTES).string());
            return target == null ? null : url.resolve(target);
        }
    }
    
    private static boolean isHtml(Response response)
    {
        MediaType type = response.body() == null ? null : response.body().contentType();
        return type != null && type.subtype().contains("html");
    }
}
