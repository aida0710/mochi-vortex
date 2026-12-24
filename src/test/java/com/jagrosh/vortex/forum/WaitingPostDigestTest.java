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

import com.jagrosh.vortex.forum.ForumPostClient.PostState;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.exceptions.ErrorResponseException;
import net.dv8tion.jda.api.requests.ErrorResponse;
import net.dv8tion.jda.api.utils.messages.MessageCreateData;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import static com.jagrosh.vortex.forum.ForumStandIn.*;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

public class WaitingPostDigestTest
{
    private final static long FIRST_POST_ID = 800000000000000001L;
    private final static Instant NINE_IN_TOKYO = Instant.parse("2026-12-24T00:00:00Z");
    
    private final ForumPostClient client = mock(ForumPostClient.class);
    private final Clock clock = mock(Clock.class);
    private Instant now = NINE_IN_TOKYO.minus(Duration.ofMinutes(1));
    private ForumStandIn discord;
    private WaitingPostDigest digest;
    
    @Before
    public void setUp() throws Exception
    {
        discord = new ForumStandIn("vortex-waiting-post-digest");
        discord.database.settings.setTimezone(discord.guild, ZoneId.of("Asia/Tokyo"));
        discord.service.replaceSupports(discord.guild, discord.staff, List.of(SUPPORT));
        when(clock.instant()).thenAnswer(call -> now);
        when(client.fetch(any(), anyLong())).thenReturn(new PostState("起動しません [1.21]", List.of(OPENED), false));
        digest = new WaitingPostDigest(discord.vortex, client, clock, Runnable::run);
    }
    
    @After
    public void close()
    {
        discord.close();
    }
    
    @Test
    public void listIsSentOnceAtTheChosenHourOfTheServer()
    {
        saveWaitingPosts(1);
        digest.sendWhenHourChanged();
        verify(discord.notifyChannel, never()).sendMessage(any(MessageCreateData.class));
        for(int minute = 0; minute < 120; minute++)
        {
            now = NINE_IN_TOKYO.plus(Duration.ofMinutes(minute));
            digest.sendWhenHourChanged();
        }
        MessageEmbed list = sentList();
        assertEquals("返信待ちの投稿（1 件）", list.getTitle());
        assertTrue(list.getDescription(), list.getDescription().contains(
                "[起動しません \\[1.21\\]](https://discord.com/channels/" + GUILD_ID + "/" + FIRST_POST_ID + ") — 未確認"));
    }
    
    @Test
    public void longListIsShortenedAndDeletedPostsAreDropped()
    {
        saveWaitingPosts(13);
        ErrorResponseException deleted = mock(ErrorResponseException.class);
        when(deleted.getErrorResponse()).thenReturn(ErrorResponse.UNKNOWN_CHANNEL);
        when(client.fetch(any(), eq(FIRST_POST_ID))).thenThrow(deleted);
        now = NINE_IN_TOKYO;
        digest.sendWhenHourChanged();
        MessageEmbed list = sentList();
        assertEquals("返信待ちの投稿（12 件）", list.getTitle());
        assertTrue(list.getDescription(), list.getDescription().endsWith("ほか 2 件"));
        assertNull(discord.database.forumPosts.find(FIRST_POST_ID));
    }
    
    @Test
    public void nothingIsSentWhenNoPostIsWaiting()
    {
        now = NINE_IN_TOKYO;
        digest.sendWhenHourChanged();
        verify(discord.notifyChannel, never()).sendMessage(any(MessageCreateData.class));
    }
    
    /**
     * FIRST_POST_ID の投稿が、いちばん長く待っている。
     */
    private void saveWaitingPosts(int count)
    {
        for(int index = 0; index < count; index++)
            discord.database.forumPosts.save(new ForumPost(GUILD_ID, FORUM_ID, FIRST_POST_ID + index, POSTER_ID, 1, OPENED, 
                    NINE_IN_TOKYO.minus(Duration.ofHours(count - index)), false, false));
    }
    
    private MessageEmbed sentList()
    {
        ArgumentCaptor<MessageCreateData> sent = ArgumentCaptor.forClass(MessageCreateData.class);
        verify(discord.notifyChannel).sendMessage(sent.capture());
        return sent.getValue().getEmbeds().get(0);
    }
}
