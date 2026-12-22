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

import com.jagrosh.vortex.utils.OtherUtil;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class DomainListTest
{
    private final DomainList domains = new DomainList(List.of("sh.st", "discörd.com"));
    
    @Test
    public void domainIsFoundHoweverItIsWritten()
    {
        for(String text: List.of("https://sh.st/abc", "HTTP://SH.ST", "sh.st/abc", "詳細はsh.st/abcへ", "これ(sh.st)", "||https://sh.st/a||", 
                "_sh.st/abc_", "見て sh.st.", "https://sh.st:443/a", "https://example.com/?u=https://sh.st/a", "https://discörd.com/gift"))
            assertTrue(text, domains.isAnyWrittenIn(text));
    }
    
    @Test
    public void subdomainsAreIncluded()
    {
        assertTrue(domains.isAnyWrittenIn("https://www.sh.st/abc"));
    }
    
    @Test
    public void domainsThatOnlyShareSomeLettersAreNotFound()
    {
        for(String text: List.of("https://fresh.store/", "https://fresh.st/", "https://sh.store/", "https://my-sh.st/", "https://sh.st.example.com/", "https://example.com/"))
            assertFalse(text, domains.isAnyWrittenIn(text));
    }
    
    @Test
    public void domainAfterALongRunOfDotsIsFound()
    {
        assertTrue(domains.isAnyWrittenIn("a.".repeat(4000) + "sh.st"));
    }
    
    @Test
    public void everyListedReferralDomainIsFound()
    {
        List<String> listed = List.of(OtherUtil.readLines("referral_domains"));
        DomainList referralDomains = new DomainList(listed);
        assertFalse(listed.isEmpty());
        for(String domain: listed)
            assertTrue(domain, referralDomains.isAnyWrittenIn("https://" + domain + "/a"));
    }
}
