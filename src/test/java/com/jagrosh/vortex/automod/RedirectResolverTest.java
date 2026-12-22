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
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

public class RedirectResolverTest
{
    private WebStandIn web;
    private RedirectResolver resolver;
    
    @Before
    public void setUp() throws Exception
    {
        web = new WebStandIn();
        resolver = new RedirectResolver(web.address());
    }
    
    @After
    public void tearDown()
    {
        web.close();
    }
    
    @Test
    public void httpRedirectsAndMetaRefreshAreFollowedInTurn()
    {
        web.redirect("http://short.example/a", "http://landing.example/support")
                .html("http://landing.example/support", "<html><head><meta http-equiv=\"refresh\" content=\"0; url=/invite\"></head></html>")
                .html("http://landing.example/invite", "<html></html>");
        assertEquals(List.of("http://landing.example/support", "http://landing.example/invite"), resolver.findRedirects("http://short.example/a"));
    }
    
    @Test
    public void linkWithoutRedirectHasNoRedirects()
    {
        web.html("http://plain.example/", "<html></html>");
        assertEquals(List.of(), resolver.findRedirects("http://plain.example/"));
    }
    
    @Test
    public void redirectLoopIsFollowedOnlyOnce()
    {
        web.redirect("http://loop.example/a", "http://loop.example/b").redirect("http://loop.example/b", "http://loop.example/a");
        assertEquals(List.of("http://loop.example/b", "http://loop.example/a"), resolver.findRedirects("http://loop.example/a"));
    }
    
    @Test
    public void endlessRedirectsStopAtTheLimit()
    {
        for(int i = 0; i < 20; i++)
            web.redirect("http://deep.example/" + i, "http://deep.example/" + (i + 1));
        assertEquals(10, resolver.findRedirects("http://deep.example/0").size());
        assertEquals(10, web.requested().size());
    }
    
    @Test
    public void overlongUrlsAreCutButStillFollowed()
    {
        String padding = "a".repeat(5000);
        web.redirect("http://short.example/a", "http://long.example/" + padding + "1")
                .redirect("http://long.example/" + padding + "1", "http://long.example/" + padding + "2")
                .redirect("http://long.example/" + padding + "2", "http://landing.example/");
        List<String> redirects = resolver.findRedirects("http://short.example/a");
        assertEquals(3, redirects.size());
        assertEquals(2000, redirects.get(0).length());
        assertEquals("http://landing.example/", redirects.get(2));
    }
    
    @Test
    public void nonWebTargetsAreNotFollowed()
    {
        web.redirect("http://short.example/app", "discord://-/invite/abc").redirect("http://short.example/file", "file:///etc/passwd");
        assertEquals(List.of(), resolver.findRedirects("http://short.example/app"));
        assertEquals(List.of(), resolver.findRedirects("http://short.example/file"));
    }
    
    @Test
    public void sameLinkIsNotRequestedAgain()
    {
        web.redirect("http://short.example/a", "http://landing.example/");
        List<String> first = resolver.findRedirects("http://short.example/a");
        assertEquals(first, resolver.findRedirects("http://short.example/a"));
        assertEquals(List.of("http://short.example/a", "http://landing.example/"), web.requested());
    }
    
    @Test
    public void linksAreNeverRequestedWithoutTheProxy()
    {
        InetSocketAddress closed = web.address();
        web.close();
        assertEquals(List.of(), new RedirectResolver(closed).findRedirects("http://127.0.0.1:" + closed.getPort() + "/"));
    }
}
