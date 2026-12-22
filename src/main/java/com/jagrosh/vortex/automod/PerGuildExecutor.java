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

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * サーバー（ギルド）ごとに同時に動く数を制限して、処理を別のスレッドで進める。
 * 1つのサーバーで時間のかかる処理が溜まっても、ほかのサーバーの処理は待たされない。
 */
class PerGuildExecutor
{
    private final static Logger LOG = LoggerFactory.getLogger(PerGuildExecutor.class);
    
    // 1つのサーバーで同時に動かす数
    static final int MAX_RUNNING = 4;
    // 1つのサーバーで順番待ちにできる数。超えた分は実行しない
    static final int MAX_WAITING = 100;
    
    private static class GuildTasks
    {
        private final Queue<Runnable> waiting = new ArrayDeque<>();
        private int running = 0;
    }
    
    private final Executor threads;
    // 動いている処理があるサーバーだけが入る
    private final Map<Long,GuildTasks> tasksByGuild = new HashMap<>();
    
    PerGuildExecutor(Executor threads)
    {
        this.threads = threads;
    }
    
    void execute(long guildId, Runnable task)
    {
        synchronized(tasksByGuild)
        {
            GuildTasks tasks = tasksByGuild.computeIfAbsent(guildId, id -> new GuildTasks());
            if(tasks.running >= MAX_RUNNING)
            {
                if(tasks.waiting.size() < MAX_WAITING)
                    tasks.waiting.add(task);
                else
                    LOG.warn("Too many tasks are waiting in guild {}; skipped one", guildId);
                return;
            }
            tasks.running++;
        }
        threads.execute(() -> runUntilNoneIsWaiting(guildId, task));
    }
    
    private void runUntilNoneIsWaiting(long guildId, Runnable first)
    {
        for(Runnable task = first; task != null; task = nextOf(guildId))
        {
            try
            {
                task.run();
            }
            // Errorでもここで止める。抜けると動いている数が減らず、そのサーバーの処理が二度と動かなくなる
            catch(Throwable failure)
            {
                LOG.error("A task failed in guild " + guildId, failure);
            }
        }
    }
    
    /**
     * @return 次に動かす処理。順番待ちが無ければ、動いている数を1つ減らしてnull
     */
    private Runnable nextOf(long guildId)
    {
        synchronized(tasksByGuild)
        {
            GuildTasks tasks = tasksByGuild.get(guildId);
            Runnable next = tasks.waiting.poll();
            if(next == null && --tasks.running == 0)
                tasksByGuild.remove(guildId);
            return next;
        }
    }
}
