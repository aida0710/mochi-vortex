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
package com.jagrosh.vortex.utils;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class KeyedExecutorTest
{
    private final static long BUSY_KEY = 1L;
    private final static long OTHER_KEY = 2L;
    private final static int MAX_RUNNING = 4;
    private final static int MAX_WAITING = 100;
    
    // スレッドの代役。渡された処理を溜めておき、テストから1つずつ動かす
    private final List<Runnable> threads = new ArrayList<>();
    private final List<String> finished = new ArrayList<>();
    private final KeyedExecutor executor = new KeyedExecutor(threads::add, MAX_RUNNING, MAX_WAITING);
    
    @Test
    public void busyKeyDoesNotOccupyTheThreadsOfOtherKeys()
    {
        for(int i = 0; i < MAX_RUNNING * 3; i++)
            executor.execute(BUSY_KEY, () -> {});
        assertEquals(MAX_RUNNING, threads.size());
        executor.execute(OTHER_KEY, () -> {});
        assertEquals(MAX_RUNNING + 1, threads.size());
    }
    
    @Test
    public void waitingTasksRunInOrderEvenAfterAFailure()
    {
        for(int i = 0; i < MAX_RUNNING; i++)
            executor.execute(BUSY_KEY, () -> { throw new StackOverflowError("テスト用の失敗"); });
        executor.execute(BUSY_KEY, () -> finished.add("first"));
        executor.execute(BUSY_KEY, () -> finished.add("second"));
        threads.remove(0).run();
        assertEquals(List.of("first", "second"), finished);
    }
    
    @Test
    public void keyCanRunTasksAgainAfterAllOfThemFinished()
    {
        executor.execute(BUSY_KEY, () -> finished.add("first"));
        threads.remove(0).run();
        executor.execute(BUSY_KEY, () -> finished.add("second"));
        threads.remove(0).run();
        assertEquals(List.of("first", "second"), finished);
    }
    
    @Test
    public void tasksOverTheWaitingLimitAreSkipped()
    {
        for(int i = 0; i < MAX_RUNNING; i++)
            executor.execute(BUSY_KEY, () -> {});
        for(int i = 0; i < MAX_WAITING + 5; i++)
            executor.execute(BUSY_KEY, () -> finished.add("waited"));
        threads.forEach(Runnable::run);
        assertEquals(MAX_WAITING, finished.size());
    }
}
