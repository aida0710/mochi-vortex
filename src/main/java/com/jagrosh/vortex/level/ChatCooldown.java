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
package com.jagrosh.vortex.level;

import com.jagrosh.vortex.Constants;
import com.jagrosh.vortex.utils.FixedCache;
import java.time.OffsetDateTime;
import net.dv8tion.jda.api.entities.Member;

/**
 * メンバーごとの、最後にチャットを数えた時刻。メモリーだけに持つので、Botを再起動するとクールタイムは終わる。
 */
class ChatCooldown
{
    private record Chatter(long guildId, long userId) {}
    
    // 人数が多くて古い記録が押し出されても、クールタイムが早く終わるだけで済む
    private final FixedCache<Chatter, OffsetDateTime> lastCounted = new FixedCache<>(Constants.DEFAULT_CACHE_SIZE);
    
    /**
     * チャットを数えてよければ、次のクールタイムを始める。
     *
     * @return クールタイムの途中のチャットならfalse
     */
    boolean startUnlessRunning(Member member, OffsetDateTime chattedAt, int cooldownSeconds)
    {
        if(cooldownSeconds == 0)
            return true;
        Chatter chatter = new Chatter(member.getGuild().getIdLong(), member.getIdLong());
        OffsetDateTime last = lastCounted.get(chatter);
        if(last != null && chattedAt.isBefore(last.plusSeconds(cooldownSeconds)))
            return false;
        lastCounted.put(chatter, chattedAt);
        return true;
    }
}
