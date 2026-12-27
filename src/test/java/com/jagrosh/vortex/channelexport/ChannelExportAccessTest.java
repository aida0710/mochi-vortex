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
package com.jagrosh.vortex.channelexport;

import com.jagrosh.vortex.channelexport.ChannelExport.Request;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ChannelExportAccessTest
{
    private final static long CHANNEL_ID = 200L;
    private final static long REQUESTER_ID = 10L;
    private final static long OTHER_MEMBER_ID = 11L;
    private final static ChannelExport EXPORT = ChannelExport.queued("0123456789abcdef0123456789abcdef", 
            new Request(100L, CHANNEL_ID, "運営", false, REQUESTER_ID, "もち"), 1000L);
    
    private Guild guild;
    private TextChannel channel;
    
    @Before
    public void createGuild()
    {
        guild = mock(Guild.class);
        channel = mock(TextChannel.class);
        when(guild.getGuildChannelById(CHANNEL_ID)).thenReturn(channel);
    }
    
    private Member member(long id, boolean canReadChannel)
    {
        Member member = mock(Member.class);
        when(member.getIdLong()).thenReturn(id);
        when(member.getGuild()).thenReturn(guild);
        when(member.hasPermission(channel, Permission.VIEW_CHANNEL, Permission.MESSAGE_HISTORY)).thenReturn(canReadChannel);
        return member;
    }
    
    @Test
    public void theRequesterOpensAnExportWhileTheyCanStillReadTheChannel()
    {
        assertTrue(ChannelExportAccess.canOpen(member(REQUESTER_ID, true), EXPORT));
        assertFalse("after losing access to the channel", ChannelExportAccess.canOpen(member(REQUESTER_ID, false), EXPORT));
    }
    
    @Test
    public void theRequesterStillOpensAnExportAfterTheChannelIsDeleted()
    {
        when(guild.getGuildChannelById(CHANNEL_ID)).thenReturn(null);
        assertTrue(ChannelExportAccess.canOpen(member(REQUESTER_ID, false), EXPORT));
    }
    
    @Test
    public void anotherMemberOpensAnExportOnlyAsAnAdministrator()
    {
        assertFalse("even if they can read the channel", ChannelExportAccess.canOpen(member(OTHER_MEMBER_ID, true), EXPORT));
        
        Member administrator = member(OTHER_MEMBER_ID, false);
        when(administrator.hasPermission(Permission.ADMINISTRATOR)).thenReturn(true);
        assertTrue(ChannelExportAccess.canOpen(administrator, EXPORT));
    }
    
    @Test
    public void aPrivateThreadIsReadOnlyWithTheManageThreadsPermission()
    {
        ThreadChannel privateThread = mock(ThreadChannel.class);
        when(privateThread.isPublic()).thenReturn(false);
        Member member = mock(Member.class);
        when(member.hasPermission(privateThread, Permission.VIEW_CHANNEL, Permission.MESSAGE_HISTORY)).thenReturn(true);
        assertFalse(ChannelExportAccess.canRead(member, privateThread));
        
        when(member.hasPermission(privateThread, Permission.MANAGE_THREADS)).thenReturn(true);
        assertTrue(ChannelExportAccess.canRead(member, privateThread));
    }
}
