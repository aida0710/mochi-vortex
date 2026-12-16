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
package com.jagrosh.vortex;

import com.jagrosh.vortex.i18n.Language;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.i18n.Messages;
import com.jagrosh.vortex.web.WebConfig;
import java.util.List;
import net.dv8tion.jda.api.components.buttons.Button;
import org.junit.Test;
import static org.junit.Assert.*;

public class GuildWelcomeTest
{
    private final Localizer japanese = new Localizer(new Messages(), Language.JAPANESE);
    
    @Test
    public void linksToTheSettingsOfTheServerAndTheDocs()
    {
        assertEquals(List.of("https://vortex.example.com/guilds/1234", "https://vortex.example.com/docs/"), urls(true, "https://vortex.example.com"));
    }
    
    @Test
    public void linksOnlyToTheDocsOnGitHubWhenTheWebPageIsOff()
    {
        List<String> urls = urls(false, "");
        assertEquals(1, urls.size());
        assertTrue(urls.get(0), urls.get(0).startsWith("https://github.com/"));
    }
    
    private List<String> urls(boolean webEnabled, String publicUrl)
    {
        WebConfig web = new WebConfig(webEnabled, 8080, publicUrl, "", "", "", 0);
        return GuildWelcome.linkButtons(japanese, web, "1234").stream().map(Button::getUrl).toList();
    }
}
