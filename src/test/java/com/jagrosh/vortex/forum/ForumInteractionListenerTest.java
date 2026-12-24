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
package com.jagrosh.vortex.forum;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.modals.Modal;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static com.jagrosh.vortex.forum.ForumStandIn.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

public class ForumInteractionListenerTest
{
    private final static long POST_ID = 800000000000000001L;
    
    private ForumStandIn discord;
    private ForumPostHandler handler;
    private ForumInteractionListener listener;
    
    @Before
    public void setUp() throws Exception
    {
        discord = new ForumStandIn("vortex-forum-interactions");
        discord.service.replaceSupports(discord.guild, discord.staff, List.of(SUPPORT));
        discord.database.forumPosts.save(new ForumPost(GUILD_ID, FORUM_ID, POST_ID, POSTER_ID, 1L, OPENED, Instant.EPOCH.plusSeconds(1), false, false));
        handler = spy(new ForumPostHandler(discord.vortex, mock(ForumPostClient.class), Clock.systemUTC(), task -> {}));
        when(discord.vortex.getForumPostHandler()).thenReturn(handler);
        listener = new ForumInteractionListener(discord.vortex);
    }
    
    @After
    public void close()
    {
        discord.close();
    }
    
    @Test
    public void staffChangesTheStatus()
    {
        press(discord.staff, ForumButtonId.ofStatus(ANSWERED));
        assertChangedTo(new StatusChange(ANSWERED, "<@" + STAFF_ID + ">", null));
    }
    
    @Test
    public void posterCannotUseTheStatusButtons()
    {
        assertRefused(press(discord.poster, ForumButtonId.ofStatus(ANSWERED)), "対応するロールのメンバーのみ");
    }
    
    @Test
    public void posterAndStaffCanMarkThePostAsResolved()
    {
        press(discord.poster, ForumButtonId.RESOLVE);
        assertChangedTo(new StatusChange(RESOLVED, "<@" + POSTER_ID + ">", null));
        press(discord.staff, ForumButtonId.RESOLVE);
        assertChangedTo(new StatusChange(RESOLVED, "<@" + STAFF_ID + ">", null));
    }
    
    @Test
    public void otherUsersCannotMarkThePostAsResolved()
    {
        assertRefused(press(discord.member(1L, List.of()), ForumButtonId.RESOLVE), "投稿者と対応するロール");
    }
    
    @Test
    public void statusThatRequiresAReasonOpensTheInput()
    {
        ButtonInteractionEvent event = press(discord.staff, ForumButtonId.ofStatus(ACCEPTED));
        verify(event).replyModal(any(Modal.class));
        verify(handler, never()).changeStatusByButton(anyLong(), any(), any());
    }
    
    @Test
    public void enteredReasonIsPassedWithTheStatus()
    {
        ModalInteractionEvent event = mock(ModalInteractionEvent.class, RETURNS_DEEP_STUBS);
        when(event.getModalId()).thenReturn(ForumButtonId.ofReason(ACCEPTED));
        when(event.getChannelIdLong()).thenReturn(POST_ID);
        when(event.getGuild()).thenReturn(discord.guild);
        when(event.getMember()).thenReturn(discord.staff);
        when(event.getValue("reason").getAsString()).thenReturn("次の版で対応します");
        listener.onEvent(event);
        assertChangedTo(new StatusChange(ACCEPTED, "<@" + STAFF_ID + ">", "次の版で対応します"));
    }
    
    @Test
    public void buttonOfTheCurrentStatusIsRefused()
    {
        assertRefused(press(discord.staff, ForumButtonId.ofStatus(OPENED)), "すでに");
    }
    
    @Test
    public void buttonOfARemovedStatusIsRefused()
    {
        assertRefused(press(discord.staff, ForumButtonId.ofStatus(VERSION)), "現在の設定では使用できません");
    }
    
    @Test
    public void buttonIsRefusedWhileTheForumIsOff()
    {
        discord.service.replaceSupports(discord.guild, discord.staff, List.of(SUPPORT.withEnabled(false)));
        assertRefused(press(discord.staff, ForumButtonId.ofStatus(ANSWERED)), "管理されていません");
    }
    
    private ButtonInteractionEvent press(Member member, String buttonId)
    {
        ButtonInteractionEvent event = mock(ButtonInteractionEvent.class, RETURNS_DEEP_STUBS);
        when(event.getComponentId()).thenReturn(buttonId);
        when(event.getChannelIdLong()).thenReturn(POST_ID);
        when(event.getGuild()).thenReturn(discord.guild);
        when(event.getMember()).thenReturn(member);
        listener.onEvent(event);
        return event;
    }
    
    private void assertChangedTo(StatusChange change)
    {
        verify(handler).changeStatusByButton(eq(POST_ID), eq(change), any());
    }
    
    private void assertRefused(ButtonInteractionEvent event, String reason)
    {
        verify(event).reply(contains(reason));
        verify(event, never()).deferEdit();
        verify(handler, never()).changeStatusByButton(anyLong(), any(), any());
    }
}
