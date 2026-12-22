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

import com.jagrosh.vortex.utils.FixedCache;
import java.util.ArrayList;
import java.util.List;

/**
 * スレッドの名前の変更を、変更された順に覚えておく。違反した名前へ続けて変更されても、最初の違反より前の名前に戻すために使う。
 */
public class ThreadRenameHistory
{
    private static final int THREADS_REMEMBERED = 200;
    // 名前を戻すまでの間に、続けて変更できる回数より多ければよい
    private static final int RENAMES_REMEMBERED = 10;
    
    private final FixedCache<Long,List<Rename>> renamesByThread = new FixedCache<>(THREADS_REMEMBERED);
    
    /**
     * 変更の検査は並行して進み、終わる順は決まっていないので、変更が届いた時点で呼ぶ。
     */
    public synchronized Rename add(long threadId, String oldName)
    {
        List<Rename> renames = renamesByThread.get(threadId);
        if(renames == null)
        {
            renames = new ArrayList<>();
            renamesByThread.put(threadId, renames);
        }
        if(renames.size() == RENAMES_REMEMBERED)
            renames.removeFirst();
        Rename rename = new Rename(renames, oldName);
        renames.add(rename);
        return rename;
    }
    
    public final class Rename
    {
        private final List<Rename> renamesOfThread;
        private final String oldName;
        private boolean isRejected = false;
        
        private Rename(List<Rename> renamesOfThread, String oldName)
        {
            this.renamesOfThread = renamesOfThread;
            this.oldName = oldName;
        }
        
        /**
         * 違反した変更として記録する。
         *
         * @return 戻す名前。直前の変更も違反していたら、続いている違反のうち最初の変更の前の名前
         */
        public String reject()
        {
            synchronized(ThreadRenameHistory.this)
            {
                isRejected = true;
                String nameToRestore = oldName;
                for(int i = renamesOfThread.indexOf(this) - 1; i >= 0 && renamesOfThread.get(i).isRejected; i--)
                    nameToRestore = renamesOfThread.get(i).oldName;
                return nameToRestore;
            }
        }
    }
}
