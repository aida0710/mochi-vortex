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

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * インターネット上のWebサイトの代役。HTTPプロキシとして動き、登録したURLに決まった応答を返す。
 */
final class WebStandIn implements AutoCloseable
{
    private record Page(int status, Map<String,String> headers, String body) {}
    
    private final Map<String,Page> pages = new ConcurrentHashMap<>();
    private final List<String> requested = new CopyOnWriteArrayList<>();
    private final HttpServer server;
    
    WebStandIn() throws IOException
    {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", this::respond);
        server.start();
    }
    
    WebStandIn redirect(String url, String location)
    {
        pages.put(url, new Page(302, Map.of("Location", location), ""));
        return this;
    }
    
    WebStandIn html(String url, String html)
    {
        pages.put(url, new Page(200, Map.of("Content-Type", "text/html; charset=utf-8"), html));
        return this;
    }
    
    InetSocketAddress address()
    {
        return server.getAddress();
    }
    
    /**
     * @return 接続を受けたURL。受けた順
     */
    List<String> requested()
    {
        return requested;
    }
    
    private void respond(HttpExchange exchange) throws IOException
    {
        String url = exchange.getRequestURI().toString();
        requested.add(url);
        Page page = pages.getOrDefault(url, new Page(404, Map.of(), ""));
        page.headers().forEach(exchange.getResponseHeaders()::set);
        byte[] body = page.body().getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(page.status(), body.length == 0 ? -1 : body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }
    
    @Override
    public void close()
    {
        server.stop(0);
    }
}
