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

import java.util.List;
import java.util.Map;
import org.junit.Test;
import static com.jagrosh.vortex.forum.ForumStandIn.*;
import static org.junit.Assert.*;

public class ForumSupportTest
{
    private final static long[] OTHER_TAGS = {11, 12, 13, 14, 15};
    
    @Test
    public void newStatusReplacesThePreviousOneAndKeepsOtherTags()
    {
        assertEquals(List.of(ANSWERED, VERSION), SUPPORT.tagsWithStatus(List.of(OPENED, VERSION), ANSWERED));
        assertEquals(List.of(RESOLVED), SUPPORT.tagsWithStatus(List.of(OPENED, RESOLVED), RESOLVED));
    }
    
    @Test
    public void statusIsKeptWhenThePostAlreadyHasTheMaximumNumberOfTags()
    {
        List<Long> applied = List.of(OTHER_TAGS[0], OTHER_TAGS[1], OTHER_TAGS[2], OTHER_TAGS[3], OTHER_TAGS[4]);
        assertEquals(List.of(OPENED, OTHER_TAGS[0], OTHER_TAGS[1], OTHER_TAGS[2], OTHER_TAGS[3]), SUPPORT.tagsWithStatus(applied, OPENED));
    }
    
    @Test
    public void changedAnswerReplacesTheTagOfThePreviousAnswer()
    {
        ForumSupport support = SUPPORT.withQuestionnaire(QUESTIONNAIRE);
        assertEquals(List.of(OPENED, PAPER, VERSION), support.tagsWithAnswers(List.of(OPENED, VERSION), Map.of(SOFTWARE, "Paper")));
        assertEquals(List.of(OPENED, VERSION), support.tagsWithAnswers(List.of(OPENED, PAPER, VERSION), Map.of(SOFTWARE, "Fabric")));
    }
    
    @Test
    public void tagAddedByHandIsTheNewStatus()
    {
        assertEquals(RESOLVED, SUPPORT.statusAmong(List.of(OPENED, RESOLVED), OPENED));
        assertEquals(OPENED, SUPPORT.statusAmong(List.of(VERSION, OPENED), OPENED));
        assertEquals(ForumSupport.NO_STATUS, SUPPORT.statusAmong(List.of(VERSION), OPENED));
    }
}
