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

import com.jagrosh.vortex.forum.ForumPostClient.PostMessage;
import com.jagrosh.vortex.forum.ForumPostClient.PostState;
import com.jagrosh.vortex.forum.ForumPostClient.UserMessage;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.MessageType;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.entities.channel.unions.GuildMessageChannelUnion;
import net.dv8tion.jda.api.exceptions.ErrorResponseException;
import net.dv8tion.jda.api.requests.ErrorResponse;
import net.dv8tion.jda.api.utils.messages.MessageCreateData;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InOrder;
import static com.jagrosh.vortex.forum.ForumStandIn.*;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

public class ForumPostHandlerTest
{
    private final static long POST_ID = 800000000000000001L;
    private final static long REPLY_ID = 800000000000000002L;
    private final static long PANEL_ID = 900000000000000001L;
    private final static long QUESTIONNAIRE_ID = 900000000000000002L;
    private final static Duration INACTIVE = Duration.ofDays(INACTIVE_DAYS);
    
    private final ForumPostClient client = mock(ForumPostClient.class);
    private final Clock clock = mock(Clock.class);
    private final ThreadChannel thread = thread();
    private Instant now = Instant.parse("2026-12-24T00:00:00Z");
    private ForumStandIn discord;
    private ForumPostHandler handler;
    
    @Before
    public void setUp() throws Exception
    {
        discord = new ForumStandIn("vortex-forum-post-handler");
        discord.service.replaceSupports(discord.guild, discord.staff, List.of(SUPPORT));
        when(clock.instant()).thenAnswer(call -> now);
        when(client.send(any(), eq(POST_ID), any())).thenReturn(PANEL_ID);
        when(client.latestUserMessage(any(), eq(POST_ID))).thenReturn(Optional.empty());
        doAnswer(call -> 
        {
            showTags(call.getArgument(2), false);
            return null;
        }).when(client).replaceTags(any(), eq(POST_ID), any());
        handler = new ForumPostHandler(discord.vortex, client, clock, Runnable::run);
    }
    
    @After
    public void close()
    {
        discord.close();
    }
    
    // ---- 発言
    
    @Test
    public void newPostGetsTheOpenedStatusAndThePanel()
    {
        open();
        verify(client).replaceTags(any(), eq(POST_ID), eq(List.of(OPENED, VERSION)));
        assertEquals(new ForumPost(GUILD_ID, FORUM_ID, POST_ID, POSTER_ID, PANEL_ID, OPENED, now, false, false), post());
    }
    
    @Test
    public void postMadeBeforeTurningOnIsNotManaged()
    {
        showTags(List.of(OPENED), false);
        speak(discord.staff);
        assertNull(post());
        verify(client, never()).send(any(), anyLong(), any());
    }
    
    @Test
    public void staffReplyChangesTheStatus()
    {
        open();
        speak(discord.staff);
        assertStatus(ANSWERED);
        assertTrue(post().staffSpokeLast());
        verify(client).edit(any(), eq(new PostMessage(POST_ID, PANEL_ID)), any());
    }
    
    @Test
    public void replyOfAnotherUserDoesNotChangeTheStatus()
    {
        open();
        speak(discord.member(1L, List.of()));
        assertStatus(OPENED);
    }
    
    @Test
    public void systemMessageIsNotAReply()
    {
        open();
        Message notice = message(REPLY_ID, discord.staff);
        when(notice.getType()).thenReturn(MessageType.CHANNEL_PINNED_ADD);
        handler.onMessage(notice);
        assertStatus(OPENED);
    }
    
    @Test
    public void posterReopensAResolvedPost()
    {
        open();
        press(RESOLVED);
        speak(discord.poster);
        assertStatus(ANSWERED);
    }
    
    // ---- 発言が止まった投稿
    
    @Test
    public void silentPostAfterAStaffReplyIsResolvedAndArchivedAgain()
    {
        open();
        speak(discord.staff);
        now = now.plus(INACTIVE);
        showTags(List.of(ANSWERED, VERSION), true);
        handler.checkInactivePosts();
        assertStatus(RESOLVED);
        verify(client).archive(any(), eq(POST_ID));
    }
    
    @Test
    public void silentPostAfterThePosterIsResolvedOnlyAfterAsking()
    {
        open();
        speak(discord.staff);
        speak(discord.poster);
        now = now.plus(INACTIVE);
        handler.checkInactivePosts();
        handler.checkInactivePosts();
        verify(client, times(1)).send(any(), eq(POST_ID), argThat(ForumPostHandlerTest::isQuestion));
        assertStatus(ANSWERED);
        now = now.plus(INACTIVE);
        handler.checkInactivePosts();
        assertStatus(RESOLVED);
        // アーカイブされていなかった投稿は、そのままにする
        verify(client, never()).archive(any(), anyLong());
    }
    
    @Test
    public void replyToTheQuestionStartsCountingAgain()
    {
        open();
        speak(discord.staff);
        speak(discord.poster);
        now = now.plus(INACTIVE);
        handler.checkInactivePosts();
        speak(discord.poster);
        now = now.plus(INACTIVE).minusSeconds(1);
        handler.checkInactivePosts();
        assertFalse(post().askedPoster());
        assertStatus(ANSWERED);
    }
    
    @Test
    public void messageSentWhileTheBotWasOffKeepsThePostOpen()
    {
        open();
        speak(discord.staff);
        now = now.plus(INACTIVE);
        Instant sentAt = now.minusSeconds(60);
        when(client.latestUserMessage(any(), eq(POST_ID))).thenReturn(Optional.of(new UserMessage(POSTER_ID, sentAt)));
        handler.checkInactivePosts();
        assertStatus(ANSWERED);
        assertEquals(sentAt, post().silentSince());
        assertFalse(post().staffSpokeLast());
    }
    
    @Test
    public void lastRecordedMessageIsNotTakenAsANewOne()
    {
        open();
        speak(discord.staff);
        // データベースには秒の単位で残るので、Discordの時刻のほうが少しだけ後になる
        when(client.latestUserMessage(any(), eq(POST_ID))).thenReturn(Optional.of(new UserMessage(STAFF_ID, post().silentSince().plusMillis(900))));
        now = now.plus(INACTIVE);
        handler.checkInactivePosts();
        assertStatus(RESOLVED);
    }
    
    @Test
    public void silentPostWithAnotherStatusIsLeftAlone()
    {
        open();
        press(ACCEPTED);
        now = now.plus(INACTIVE.multipliedBy(2));
        handler.checkInactivePosts();
        assertStatus(ACCEPTED);
    }
    
    // ---- タグとボタン
    
    @Test
    public void tagChangedByHandBecomesTheOnlyStatus()
    {
        open();
        showTags(List.of(OPENED, RESOLVED, VERSION), false);
        handler.onTagsChanged(thread, List.of(OPENED, RESOLVED, VERSION));
        assertStatus(RESOLVED);
        verify(client).replaceTags(any(), eq(POST_ID), eq(List.of(RESOLVED, VERSION)));
    }
    
    @Test
    public void tagEventThatArrivesAfterANewerChangeIsIgnored()
    {
        open();
        press(ACCEPTED);
        press(RESOLVED);
        handler.onTagsChanged(thread, List.of(ACCEPTED, VERSION));
        assertStatus(RESOLVED);
    }
    
    @Test
    public void notificationIsSentOnlyForStatusesThatNotify()
    {
        open();
        press(ANSWERED);
        verify(discord.notifyChannel, never()).sendMessage(any(MessageCreateData.class));
        press(ACCEPTED);
        verify(discord.notifyChannel).sendMessage(any(MessageCreateData.class));
    }
    
    @Test
    public void postIsClosedAfterThePanelShowsAStatusThatCloses()
    {
        discord.service.replaceSupports(discord.guild, discord.staff, List.of(SUPPORT.withStatuses(SUPPORT.statuses().stream()
                .map(status -> status.tagId() == RESOLVED ? new ForumStatus(RESOLVED, status.buttonStyle(), false, false, true) : status)
                .collect(Collectors.toList()))));
        open();
        press(ANSWERED);
        verify(client, never()).archive(any(), anyLong());
        press(RESOLVED);
        InOrder inOrder = inOrder(client);
        inOrder.verify(client).replaceTags(any(), eq(POST_ID), eq(List.of(RESOLVED, VERSION)));
        inOrder.verify(client).edit(any(), eq(new PostMessage(POST_ID, PANEL_ID)), any());
        inOrder.verify(client).archive(any(), eq(POST_ID));
    }
    
    @Test
    public void deletedPanelIsSentAgain()
    {
        open();
        doThrow(discordError(ErrorResponse.UNKNOWN_MESSAGE)).when(client).edit(any(), any(), any());
        when(client.send(any(), eq(POST_ID), any())).thenReturn(PANEL_ID + 1);
        press(ANSWERED);
        assertStatus(ANSWERED);
        assertEquals(PANEL_ID + 1, post().panelMessageId());
    }
    
    @Test
    public void deletedPostIsForgotten()
    {
        open();
        ErrorResponseException deleted = discordError(ErrorResponse.UNKNOWN_CHANNEL);
        when(client.fetch(any(), eq(POST_ID))).thenThrow(deleted);
        Runnable onFailure = mock(Runnable.class);
        handler.changeStatusByButton(POST_ID, new StatusChange(ANSWERED, "", null), onFailure);
        verify(onFailure).run();
        assertNull(post());
    }
    
    @Test
    public void refusedChangeKeepsTheStatus()
    {
        open();
        doThrow(discordError(ErrorResponse.MISSING_PERMISSIONS)).when(client).replaceTags(any(), eq(POST_ID), any());
        Runnable onFailure = mock(Runnable.class);
        handler.changeStatusByButton(POST_ID, new StatusChange(ANSWERED, "", null), onFailure);
        verify(onFailure).run();
        assertStatus(OPENED);
    }
    
    @Test
    public void lostConnectionIsReportedToTheUser()
    {
        open();
        when(client.fetch(any(), eq(POST_ID))).thenThrow(new IllegalStateException("timeout"));
        Runnable onFailure = mock(Runnable.class);
        handler.changeStatusByButton(POST_ID, new StatusChange(ANSWERED, "", null), onFailure);
        verify(onFailure).run();
        assertStatus(OPENED);
    }
    
    // ---- 投稿者への質問
    
    @Test
    public void newPostGetsTheQuestions()
    {
        useQuestions();
        open();
        verify(client).send(any(), eq(POST_ID), argThat(ForumPostHandlerTest::isQuestionnaire));
        assertEquals(PANEL_ID, post().panelMessageId());
    }
    
    @Test
    public void answerIsShownAndTaggedInAnArchivedPost()
    {
        useQuestions();
        open();
        showTags(List.of(OPENED, VERSION), true);
        answer();
        InOrder inOrder = inOrder(client);
        inOrder.verify(client).replaceTags(any(), eq(POST_ID), eq(List.of(OPENED, PAPER, VERSION)));
        inOrder.verify(client).edit(any(), eq(new PostMessage(POST_ID, QUESTIONNAIRE_ID)), any());
    }
    
    @Test
    public void answerCountsAsAMessageOfThePoster()
    {
        useQuestions();
        open();
        speak(discord.staff);
        now = now.plus(INACTIVE).minusSeconds(1);
        answer();
        assertEquals(now, post().silentSince());
        now = now.plus(INACTIVE);
        handler.checkInactivePosts();
        verify(client).send(any(), eq(POST_ID), argThat(ForumPostHandlerTest::isQuestion));
        assertStatus(ANSWERED);
    }
    
    // ---- 部品
    
    private void useQuestions()
    {
        discord.service.replaceSupports(discord.guild, discord.staff, List.of(SUPPORT.withQuestionnaire(QUESTIONNAIRE)));
    }
    
    private void answer()
    {
        handler.applyAnswers(POST_ID, new SubmittedAnswers(discord.poster, QUESTIONNAIRE_ID, Map.of(SOFTWARE, "Paper")), () -> fail("The answer was refused"));
    }
    
    private static boolean isQuestionnaire(MessageCreateData message)
    {
        return message != null && !message.getEmbeds().isEmpty() && QUESTIONNAIRE.title().equals(message.getEmbeds().get(0).getTitle());
    }
    
    /**
     * 投稿者が、ステータスではないタグを付けて投稿する。
     */
    private void open()
    {
        showTags(List.of(VERSION), false);
        handler.onMessage(message(POST_ID, discord.poster));
    }
    
    private void speak(Member speaker)
    {
        handler.onMessage(message(REPLY_ID, speaker));
    }
    
    private void press(long statusTagId)
    {
        handler.changeStatusByButton(POST_ID, new StatusChange(statusTagId, "<@" + STAFF_ID + ">", null), () -> fail("The change was refused"));
    }
    
    private void showTags(List<Long> appliedTagIds, boolean archived)
    {
        when(client.fetch(any(), eq(POST_ID))).thenReturn(new PostState("接続できない", appliedTagIds, archived));
    }
    
    private ForumPost post()
    {
        return discord.database.forumPosts.find(POST_ID);
    }
    
    private void assertStatus(long statusTagId)
    {
        assertEquals(statusTagId, post().statusTagId());
    }
    
    private static boolean isQuestion(MessageCreateData message)
    {
        return message != null && message.getContent().contains("解決しましたか");
    }
    
    private static ErrorResponseException discordError(ErrorResponse response)
    {
        ErrorResponseException error = mock(ErrorResponseException.class);
        when(error.getErrorResponse()).thenReturn(response);
        return error;
    }
    
    private static ThreadChannel thread()
    {
        ThreadChannel thread = (ThreadChannel) mock(GuildMessageChannelUnion.class, 
                withSettings().extraInterfaces(ThreadChannel.class).defaultAnswer(RETURNS_DEEP_STUBS));
        when(thread.getIdLong()).thenReturn(POST_ID);
        when(thread.getOwnerIdLong()).thenReturn(POSTER_ID);
        when(thread.getParentChannel().getIdLong()).thenReturn(FORUM_ID);
        return thread;
    }
    
    private Message message(long id, Member author)
    {
        Message message = mock(Message.class);
        when(message.getIdLong()).thenReturn(id);
        when(message.getType()).thenReturn(MessageType.DEFAULT);
        when(message.getGuild()).thenReturn(discord.guild);
        when(message.getGuildChannel()).thenReturn((GuildMessageChannelUnion) thread);
        when(message.getMember()).thenReturn(author);
        when(message.getTimeCreated()).thenReturn(OffsetDateTime.ofInstant(now, ZoneOffset.UTC));
        return message;
    }
}
