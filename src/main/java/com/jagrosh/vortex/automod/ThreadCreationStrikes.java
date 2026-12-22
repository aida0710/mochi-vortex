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
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;

/**
 * スレッドの作成者に、スレッド名と最初のメッセージの両方が違反していても、ストライクを1回だけ与えるための記録。
 * リンクの転送先の検査は接続を待つので、名前とメッセージのどちらの違反が先に見つかるかは決まっていない。
 * テキストチャンネルのスレッドでは、最初のメッセージを見分ける情報が無い。そのため、名前でストライクを受けた作成者の次の違反を、最初のメッセージの違反と見なす。
 */
class ThreadCreationStrikes
{
    // 記録が要るのは、スレッドの作成から最初のメッセージの検査が終わるまでの間だけ
    private static final int THREADS_REMEMBERED = 200;
    
    private enum StruckFor { NAME, MESSAGE }
    
    // キーは「スレッドのID:ユーザーのID」
    private final FixedCache<String,StruckFor> strikes = new FixedCache<>(THREADS_REMEMBERED);
    
    /**
     * 作成したスレッドの名前の違反で、ストライクを与える前に呼ぶ。
     *
     * @return ストライクを与えてよいならtrue。作成者が、そのスレッドのメッセージで既にストライクを受けていたらfalse
     */
    synchronized boolean claimForName(ThreadChannel thread, Member creator)
    {
        String key = keyOf(thread, creator);
        if(strikes.get(key) == StruckFor.MESSAGE)
            return false;
        strikes.put(key, StruckFor.NAME);
        return true;
    }
    
    /**
     * スレッドの中のメッセージの違反で、ストライクを与える前に呼ぶ。
     *
     * @return ストライクを与えてよいならtrue。送信者が、そのスレッドの名前でストライクを受けたあと、最初の1回だけfalse
     */
    synchronized boolean claimForMessage(ThreadChannel thread, Member sender)
    {
        String key = keyOf(thread, sender);
        if(strikes.get(key) == StruckFor.NAME)
        {
            strikes.pull(key);
            return false;
        }
        strikes.put(key, StruckFor.MESSAGE);
        return true;
    }
    
    private static String keyOf(ThreadChannel thread, Member member)
    {
        return thread.getIdLong() + ":" + member.getIdLong();
    }
}
