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
package com.jagrosh.vortex.automod;

import com.jagrosh.vortex.automod.ThreadRenameHistory.Rename;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class ThreadRenameHistoryTest
{
    private final static long THREAD_ID = 200000000000000001L;
    
    private final ThreadRenameHistory history = new ThreadRenameHistory();
    
    @Test
    public void nameBeforeTheFirstOfConsecutiveViolationsIsRestored()
    {
        Rename first = history.add(THREAD_ID, "雑談");
        Rename second = history.add(THREAD_ID, "違反1");
        assertEquals("雑談", first.reject());
        assertEquals("雑談", second.reject());
    }
    
    @Test
    public void theSameNameIsRestoredLastWhenViolationsAreFoundInReverse()
    {
        Rename first = history.add(THREAD_ID, "雑談");
        Rename second = history.add(THREAD_ID, "違反1");
        assertEquals("違反1", second.reject());
        assertEquals("雑談", first.reject());
    }
    
    @Test
    public void acceptedNameIsRestoredEvenAfterAnEarlierViolation()
    {
        history.add(THREAD_ID, "雑談").reject();
        history.add(THREAD_ID, "違反1");
        assertEquals("質問", history.add(THREAD_ID, "質問").reject());
    }
    
    @Test
    public void renamesOfOtherThreadsAreNotMixed()
    {
        history.add(THREAD_ID, "雑談").reject();
        assertEquals("質問", history.add(THREAD_ID + 1, "質問").reject());
    }
}
