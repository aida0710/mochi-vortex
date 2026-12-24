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
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import net.dv8tion.jda.api.entities.Member;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.*;

public class RedirectInspectorTest
{
    private final Member sender = member("1");
    private RedirectResolver resolver;
    private RedirectInspector inspector;
    
    @Before
    public void setUp()
    {
        resolver = mock(RedirectResolver.class);
        when(resolver.findRedirects(anyString())).thenAnswer(call -> List.of(call.getArgument(0) + "/moved"));
        inspector = new RedirectInspector(resolver, 
                new KeyedExecutor(Runnable::run, RedirectInspector.MAX_RUNNING_PER_GUILD, RedirectInspector.MAX_WAITING_PER_GUILD));
    }
    
    @Test
    public void linksAfterAViolationAreNotRequested()
    {
        List<String> inspected = new ArrayList<>();
        inspector.inspect(sender, List.of("a", "b", "c"), chain -> 
        {
            inspected.add(chain.link());
            return chain.link().equals("b");
        });
        assertEquals(List.of("a", "b"), inspected);
        verify(resolver, never()).findRedirects("c");
    }
    
    @Test
    public void linkWithoutRedirectIsNotInspected()
    {
        when(resolver.findRedirects("a")).thenReturn(List.of());
        inspector.inspect(sender, List.of("a"), chain -> 
        {
            fail("転送されていないリンクが検査された");
            return true;
        });
        verify(resolver).findRedirects("a");
    }
    
    @Test
    public void linksAreLimitedPerSender()
    {
        List<String> links = IntStream.range(0, RedirectInspector.MAX_LINKS_PER_SENDER - 1).mapToObj(i -> "link" + i).toList();
        inspector.inspect(sender, links, chain -> false);
        inspector.inspect(sender, List.of("last", "over"), chain -> false);
        inspector.inspect(sender, List.of("later"), chain -> false);
        inspector.inspect(member("2"), List.of("over"), chain -> false);
        verify(resolver, times(links.size())).findRedirects(startsWith("link"));
        verify(resolver).findRedirects("last");
        verify(resolver, never()).findRedirects("later");
        verify(resolver, times(1)).findRedirects("over");
    }
    
    @Test
    public void proxyMustBeHostAndPort()
    {
        assertEquals("link-proxy", RedirectInspector.parseProxy("link-proxy:3128").getHostString());
        assertEquals(3128, RedirectInspector.parseProxy("link-proxy:3128").getPort());
        for(String wrong: List.of("link-proxy", "http://link-proxy:3128", "link-proxy:3128/", ":3128"))
            assertThrows(wrong, IllegalArgumentException.class, () -> RedirectInspector.parseProxy(wrong));
    }
    
    private static Member member(String id)
    {
        Member member = mock(Member.class, RETURNS_DEEP_STUBS);
        when(member.getId()).thenReturn(id);
        return member;
    }
}
