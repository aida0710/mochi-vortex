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
package com.jagrosh.vortex.channelexport;

/**
 * 1回のエクスポートで保存できる残りの量。
 */
public class ArchiveBudget
{
    private final long limitBytes;
    private long usedBytes;
    
    public ArchiveBudget(long limitBytes)
    {
        this.limitBytes = limitBytes;
    }
    
    /**
     * @return 残りに収まるならtrue（その分を使ったことにする）。収まらなければ、何も使わずにfalse
     */
    public synchronized boolean tryUse(long bytes)
    {
        if(bytes > limitBytes - usedBytes)
            return false;
        usedBytes += bytes;
        return true;
    }
    
    /**
     * 上限を超えても書く量（メッセージの本文）を数える。本文は添付ファイルに比べて小さいので、断らない。
     */
    public synchronized void use(long bytes)
    {
        usedBytes += bytes;
    }
    
    /**
     * 書きかけで消したファイルの分を戻す。
     */
    public synchronized void giveBack(long bytes)
    {
        usedBytes -= bytes;
    }
    
    public synchronized long remainingBytes()
    {
        return Math.max(0, limitBytes - usedBytes);
    }
    
    public synchronized long usedBytes()
    {
        return usedBytes;
    }
}
