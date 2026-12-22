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
import org.junit.Test;
import static org.junit.Assert.*;

public class RedirectChainTest
{
    @Test
    public void redirectsWithinTheSameSiteAreNotOnOtherSites()
    {
        RedirectChain chain = new RedirectChain("https://example.co.jp/mypage", 
                List.of("https://login.example.co.jp/?referrer=/mypage", "https://other.co.jp/?ref=1"));
        assertEquals("https://other.co.jp/?ref=1", chain.redirectTextOnOtherSites());
        assertEquals("https://login.example.co.jp/?referrer=/mypage\nhttps://other.co.jp/?ref=1", chain.redirectText());
    }
}
