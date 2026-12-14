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

import com.jagrosh.vortex.config.GuildConfigService;
import com.jagrosh.vortex.moderation.LockdownPermissions;
import com.jagrosh.vortex.web.BotInvite;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.dv8tion.jda.api.Permission;
import org.junit.Test;
import static org.junit.Assert.*;

public class BotInviteTest
{
    private final static long INVITED = Permission.getRaw(BotInvite.PERMISSIONS);
    
    @Test
    public void invitedBotJoinsWithItsCommandsAndPermissions()
    {
        assertEquals("https://discord.com/oauth2/authorize?client_id=123&scope=bot+applications.commands&permissions=" + INVITED, 
                BotInvite.url("123"));
    }
    
    @Test
    public void invitedBotCanLockChannelsAndWriteLogsWithoutBeingAnAdministrator()
    {
        long logChannel = Permission.getRaw(GuildConfigService.LOG_CHANNEL_PERMISSIONS);
        assertEquals(LockdownPermissions.LOCKED, INVITED & LockdownPermissions.LOCKED);
        assertEquals(logChannel, INVITED & logChannel);
        assertEquals(0, INVITED & Permission.ADMINISTRATOR.getRawValue());
    }
    
    @Test
    public void documentedInviteUrlsAskForTheSamePermissions() throws Exception
    {
        for(String document: List.of("docs/setup.md", "README.md"))
        {
            Matcher url = Pattern.compile("scope=bot\\+applications\\.commands&permissions=(\\d+)").matcher(Files.readString(Path.of(document)));
            assertTrue("no invite URL in " + document, url.find());
            do
                assertEquals(document, INVITED, Long.parseLong(url.group(1)));
            while(url.find());
        }
    }
}
