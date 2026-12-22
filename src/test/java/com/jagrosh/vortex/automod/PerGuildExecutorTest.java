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

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class PerGuildExecutorTest
{
    private final static long BUSY_GUILD = 1L;
    private final static long OTHER_GUILD = 2L;
    
    // スレッドの代役。渡された処理を溜めておき、テストから1つずつ動かす
    private final List<Runnable> threads = new ArrayList<>();
    private final List<String> finished = new ArrayList<>();
    private final PerGuildExecutor executor = new PerGuildExecutor(threads::add);
    
    @Test
    public void busyGuildDoesNotOccupyTheThreadsOfOtherGuilds()
    {
        for(int i = 0; i < PerGuildExecutor.MAX_RUNNING * 3; i++)
            executor.execute(BUSY_GUILD, () -> {});
        assertEquals(PerGuildExecutor.MAX_RUNNING, threads.size());
        executor.execute(OTHER_GUILD, () -> {});
        assertEquals(PerGuildExecutor.MAX_RUNNING + 1, threads.size());
    }
    
    @Test
    public void waitingTasksRunInOrderEvenAfterAFailure()
    {
        for(int i = 0; i < PerGuildExecutor.MAX_RUNNING; i++)
            executor.execute(BUSY_GUILD, () -> { throw new IllegalStateException("テスト用の失敗"); });
        executor.execute(BUSY_GUILD, () -> finished.add("first"));
        executor.execute(BUSY_GUILD, () -> finished.add("second"));
        threads.remove(0).run();
        assertEquals(List.of("first", "second"), finished);
    }
    
    @Test
    public void guildCanRunTasksAgainAfterAllOfThemFinished()
    {
        executor.execute(BUSY_GUILD, () -> finished.add("first"));
        threads.remove(0).run();
        executor.execute(BUSY_GUILD, () -> finished.add("second"));
        threads.remove(0).run();
        assertEquals(List.of("first", "second"), finished);
    }
    
    @Test
    public void tasksOverTheWaitingLimitAreSkipped()
    {
        for(int i = 0; i < PerGuildExecutor.MAX_RUNNING; i++)
            executor.execute(BUSY_GUILD, () -> {});
        for(int i = 0; i < PerGuildExecutor.MAX_WAITING + 5; i++)
            executor.execute(BUSY_GUILD, () -> finished.add("waited"));
        threads.forEach(Runnable::run);
        assertEquals(PerGuildExecutor.MAX_WAITING, finished.size());
    }
}
