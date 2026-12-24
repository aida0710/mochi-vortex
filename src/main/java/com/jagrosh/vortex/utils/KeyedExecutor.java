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

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * キー（サーバーやフォーラムの投稿のID）ごとに同時に動く数を制限して、処理を別のスレッドで進める。
 * 1つのキーで時間のかかる処理が溜まっても、ほかのキーの処理は待たされない。
 */
public class KeyedExecutor
{
    private final static Logger LOG = LoggerFactory.getLogger(KeyedExecutor.class);
    
    private static class KeyTasks
    {
        private final Queue<Runnable> waiting = new ArrayDeque<>();
        private int running = 0;
    }
    
    private final Executor threads;
    private final int maxRunning;
    private final int maxWaiting;
    // 動いている処理があるキーだけが入る
    private final Map<Long,KeyTasks> tasksByKey = new HashMap<>();
    
    /**
     * @param maxRunning 1つのキーで同時に動かす数。1なら、渡した順に1つずつ動かす
     * @param maxWaiting 1つのキーで順番待ちにできる数。超えた分は実行しない
     */
    public KeyedExecutor(Executor threads, int maxRunning, int maxWaiting)
    {
        this.threads = threads;
        this.maxRunning = maxRunning;
        this.maxWaiting = maxWaiting;
    }
    
    public void execute(long key, Runnable task)
    {
        synchronized(tasksByKey)
        {
            KeyTasks tasks = tasksByKey.computeIfAbsent(key, id -> new KeyTasks());
            if(tasks.running >= maxRunning)
            {
                if(tasks.waiting.size() < maxWaiting)
                    tasks.waiting.add(task);
                else
                    LOG.warn("Too many tasks are waiting for {}; skipped one", key);
                return;
            }
            tasks.running++;
        }
        threads.execute(() -> runUntilNoneIsWaiting(key, task));
    }
    
    private void runUntilNoneIsWaiting(long key, Runnable first)
    {
        for(Runnable task = first; task != null; task = nextOf(key))
        {
            try
            {
                task.run();
            }
            // Errorでもここで止める。抜けると動いている数が減らず、そのキーの処理が二度と動かなくなる
            catch(Throwable failure)
            {
                LOG.error("A task failed for " + key, failure);
            }
        }
    }
    
    /**
     * @return 次に動かす処理。順番待ちが無ければ、動いている数を1つ減らしてnull
     */
    private Runnable nextOf(long key)
    {
        synchronized(tasksByKey)
        {
            KeyTasks tasks = tasksByKey.get(key);
            Runnable next = tasks.waiting.poll();
            if(next == null && --tasks.running == 0)
                tasksByKey.remove(key);
            return next;
        }
    }
}
