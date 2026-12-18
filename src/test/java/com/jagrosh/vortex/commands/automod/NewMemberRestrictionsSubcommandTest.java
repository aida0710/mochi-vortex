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
package com.jagrosh.vortex.commands.automod;

import com.jagrosh.vortex.config.InvalidSettingException;
import org.junit.Test;
import static org.junit.Assert.*;

public class NewMemberRestrictionsSubcommandTest
{
    @Test
    public void durationIsReadLikeTheOtherCommands()
    {
        assertEquals(30, NewMemberRestrictionsSubcommand.parseMinutes("30m"));
        assertEquals(12 * 60, NewMemberRestrictionsSubcommand.parseMinutes(" 12H "));
        assertEquals(7 * 24 * 60, NewMemberRestrictionsSubcommand.parseMinutes("7d"));
        assertEquals(90, NewMemberRestrictionsSubcommand.parseMinutes("1h30m"));
        assertEquals(0, NewMemberRestrictionsSubcommand.parseMinutes("0"));
    }
    
    @Test
    public void durationShorterThanAMinuteBecomesOneMinute()
    {
        // 単位を省いた数は、ほかのコマンドと同じく秒
        assertEquals(1, NewMemberRestrictionsSubcommand.parseMinutes("30"));
    }
    
    @Test
    public void unreadableDurationIsRejected()
    {
        for(String unreadable: new String[]{"", "off", "-5", "99999999999"})
            assertThrows(unreadable, InvalidSettingException.class, () -> NewMemberRestrictionsSubcommand.parseMinutes(unreadable));
    }
}
