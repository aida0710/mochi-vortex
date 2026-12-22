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

import org.junit.Test;
import static org.junit.Assert.*;

public class RefreshDirectiveTest
{
    @Test
    public void targetIsReadFromMetaElement()
    {
        String target = "https://example.com/?a=1&b=2";
        assertEquals(target, RefreshDirective.targetInHtml("<head><meta charset=utf-8><meta http-equiv=\"refresh\" content=\"0; url=https://example.com/?a=1&amp;b=2\">"));
        assertEquals(target, RefreshDirective.targetInHtml("<META CONTENT='0;URL=\"https://example.com/?a=1&b=2\"' HTTP-EQUIV=Refresh />"));
    }
    
    @Test
    public void directivesWithoutTargetAreIgnored()
    {
        assertNull(RefreshDirective.targetInHtml("<meta http-equiv=\"refresh\" content=\"30\">"));
        assertNull(RefreshDirective.targetInHtml("<meta name=\"description\" content=\"0; url=https://example.com/\">"));
        assertNull(RefreshDirective.targetIn(null));
    }
    
    @Test
    public void headerValueMayOmitTheUrlKeyword()
    {
        assertEquals("/next", RefreshDirective.targetIn("0; url=/next"));
        assertEquals("https://example.com/", RefreshDirective.targetIn("0, https://example.com/"));
    }
}
