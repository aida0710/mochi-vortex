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

import com.jagrosh.vortex.config.AutomodConfig;
import com.jagrosh.vortex.config.GuildConfigService.Punishment;
import com.jagrosh.vortex.config.RecommendedSettings;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class RecommendedSettingsTest
{
    private final static AutomodConfig NOTHING_ENABLED = new AutomodConfig(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, "", 0, 0, false);
    
    @Test
    public void unsetRulesAreEnabled()
    {
        assertEquals(new AutomodConfig(2, 3, 1, 0, 10, 10, 4, 1, 2, 4, "!", 10, 10, false), RecommendedSettings.fillInAutomod(NOTHING_ENABLED));
    }
    
    @Test
    public void rulesAlreadyEnabledAreKept()
    {
        AutomodConfig chosen = new AutomodConfig(9, 8, 7, 6, 50, 20, 15, 5, 3, 6, "#", 30, 60, true);
        assertEquals(chosen, RecommendedSettings.fillInAutomod(chosen));
        assertEquals(20, RecommendedSettings.fillInAutomod(NOTHING_ENABLED.withMaxMentions(20, 0)).maxMentions());
    }
    
    @Test
    public void punishmentsAreOnlyAddedWhenThereAreNone()
    {
        List<Punishment> chosen = List.of(new Punishment(2, Action.BAN, 0));
        assertEquals(chosen, RecommendedSettings.fillInPunishments(chosen));
        List<Punishment> recommended = RecommendedSettings.fillInPunishments(List.of());
        assertFalse(recommended.isEmpty());
        assertTrue("取り返しのつかない処罰は勧めない", recommended.stream().noneMatch(punishment -> punishment.action() == Action.BAN));
    }
}
