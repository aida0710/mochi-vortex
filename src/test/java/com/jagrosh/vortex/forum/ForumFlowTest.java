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

import com.jagrosh.vortex.forum.ForumFlow.SilenceStep;
import java.time.Duration;
import java.time.Instant;
import org.junit.Test;
import static org.junit.Assert.*;

public class ForumFlowTest
{
    private final static long OPENED = 1;
    private final static long ANSWERED = 2;
    private final static long RESOLVED = 3;
    private final static long ACCEPTED = 4;
    private final static int INACTIVE_DAYS = 3;
    private final static Instant NOW = Instant.parse("2026-12-24T00:00:00Z");
    
    private final ForumFlow flow = new ForumFlow(OPENED, ANSWERED, RESOLVED, INACTIVE_DAYS, true);
    
    @Test
    public void firstStaffReplyMarksThePostAsAnswered()
    {
        assertEquals(ANSWERED, flow.statusAfterMessage(OPENED, ForumSpeaker.STAFF));
        assertEquals(ANSWERED, flow.statusAfterMessage(ForumSupport.NO_STATUS, ForumSpeaker.STAFF));
    }
    
    @Test
    public void staffReplyKeepsAStatusChosenWithAButton()
    {
        assertEquals(ACCEPTED, flow.statusAfterMessage(ACCEPTED, ForumSpeaker.STAFF));
        assertEquals(RESOLVED, flow.statusAfterMessage(RESOLVED, ForumSpeaker.STAFF));
    }
    
    @Test
    public void postWaitsForStaffUntilTheyReply()
    {
        Instant dayAgo = NOW.minus(Duration.ofHours(24));
        assertTrue(flow.isWaitingForStaff(post(OPENED, NOW, false), NOW));
        assertTrue(flow.isWaitingForStaff(post(ANSWERED, dayAgo, false), NOW));
        assertFalse(flow.isWaitingForStaff(post(ANSWERED, dayAgo.plusSeconds(1), false), NOW));
        assertFalse(flow.isWaitingForStaff(post(ANSWERED, dayAgo, true), NOW));
        assertFalse(flow.isWaitingForStaff(post(ACCEPTED, dayAgo, false), NOW));
        assertFalse(flow.isWaitingForStaff(post(RESOLVED, dayAgo, false), NOW));
    }
    
    @Test
    public void onlyThePosterReopensAResolvedPost()
    {
        assertEquals(ANSWERED, flow.statusAfterMessage(RESOLVED, ForumSpeaker.POSTER));
        assertEquals(RESOLVED, flow.statusAfterMessage(RESOLVED, ForumSpeaker.OTHER));
        assertEquals(OPENED, flow.statusAfterMessage(OPENED, ForumSpeaker.POSTER));
    }
    
    @Test
    public void resolvedPostStaysResolvedWhenReopeningIsOff()
    {
        ForumFlow withoutReopening = new ForumFlow(OPENED, ANSWERED, RESOLVED, INACTIVE_DAYS, false);
        assertEquals(RESOLVED, withoutReopening.statusAfterMessage(RESOLVED, ForumSpeaker.POSTER));
    }
    
    @Test
    public void manualFlowChangesNothing()
    {
        assertEquals(OPENED, ForumFlow.MANUAL.statusAfterMessage(OPENED, ForumSpeaker.STAFF));
        assertEquals(ForumSupport.NO_STATUS, ForumFlow.MANUAL.statusAfterMessage(ForumSupport.NO_STATUS, ForumSpeaker.STAFF));
        assertEquals(SilenceStep.WAIT, ForumFlow.MANUAL.stepFor(silentPost(ForumSupport.NO_STATUS, true, false), NOW));
    }
    
    @Test
    public void silenceAfterAStaffReplyResolvesThePost()
    {
        assertEquals(SilenceStep.RESOLVE, flow.stepFor(silentPost(ANSWERED, true, false), NOW));
    }
    
    @Test
    public void silenceAfterAnyoneElseAsksThePosterFirst()
    {
        assertEquals(SilenceStep.ASK_POSTER, flow.stepFor(silentPost(ANSWERED, false, false), NOW));
        assertEquals(SilenceStep.RESOLVE, flow.stepFor(silentPost(ANSWERED, false, true), NOW));
    }
    
    @Test
    public void silenceIsIgnoredUntilTheDaysHavePassed()
    {
        assertEquals(SilenceStep.WAIT, flow.stepFor(silentPost(ANSWERED, true, false), NOW.minusSeconds(1)));
    }
    
    @Test
    public void silenceDoesNotResolveOtherStatuses()
    {
        assertEquals(SilenceStep.WAIT, flow.stepFor(silentPost(OPENED, true, false), NOW));
        assertEquals(SilenceStep.WAIT, flow.stepFor(silentPost(ACCEPTED, true, false), NOW));
    }
    
    @Test
    public void silenceIsIgnoredAfterATagOfTheFlowWasDeleted()
    {
        ForumFlow withoutAnswered = new ForumFlow(OPENED, ForumSupport.NO_STATUS, RESOLVED, INACTIVE_DAYS, true);
        assertEquals(SilenceStep.WAIT, withoutAnswered.stepFor(silentPost(ForumSupport.NO_STATUS, true, false), NOW));
        ForumFlow withoutResolved = new ForumFlow(OPENED, ANSWERED, ForumSupport.NO_STATUS, INACTIVE_DAYS, true);
        assertEquals(SilenceStep.WAIT, withoutResolved.stepFor(silentPost(ANSWERED, true, false), NOW));
    }
    
    /**
     * @return NOWの時点で、ちょうど INACTIVE_DAYS のあいだ発言が無い投稿
     */
    private static ForumPost silentPost(long statusTagId, boolean staffSpokeLast, boolean askedPoster)
    {
        return new ForumPost(1, 2, 3, 4, 5, statusTagId, NOW.minus(Duration.ofDays(INACTIVE_DAYS)), staffSpokeLast, askedPoster);
    }
    
    private static ForumPost post(long statusTagId, Instant silentSince, boolean staffSpokeLast)
    {
        return new ForumPost(1, 1, 1, 1, 1, statusTagId, silentSince, staffSpokeLast, false);
    }
}
