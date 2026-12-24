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

import com.jagrosh.vortex.database.managers.MemberExpManager;
import com.jagrosh.vortex.database.managers.MemberExpManager.MemberExp;
import java.util.ArrayList;
import java.util.List;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;

/**
 * EXPの多い順に並べた、いまサーバーにいるメンバーの順位。
 */
public class LevelRanking
{
    /**
     * @param rank 1からの順位。EXPが同じメンバーは同じ順位にする
     */
    public record Entry(int rank, Member member, long exp) {}
    
    private final List<Entry> entries;
    
    private LevelRanking(List<Entry> entries)
    {
        this.entries = entries;
    }
    
    /**
     * サーバーを退出したメンバーのEXPは、入り直したときのために残っているので、ここで除く。
     */
    public static LevelRanking of(Guild guild, MemberExpManager memberExp)
    {
        List<Entry> entries = new ArrayList<>();
        for(MemberExp row: memberExp.findAllByExpDescending(guild.getIdLong()))
        {
            Member member = guild.getMemberById(row.userId());
            if(member == null)
                continue;
            Entry previous = entries.isEmpty() ? null : entries.get(entries.size() - 1);
            int rank = previous != null && previous.exp() == row.exp() ? previous.rank() : entries.size() + 1;
            entries.add(new Entry(rank, member, row.exp()));
        }
        return new LevelRanking(entries);
    }
    
    public List<Entry> top(int count)
    {
        return entries.subList(0, Math.min(count, entries.size()));
    }
    
    public int size()
    {
        return entries.size();
    }
    
    /**
     * @return まだチャットを数えていないメンバーならnull
     */
    public Entry entryOf(Member member)
    {
        return entries.stream().filter(entry -> entry.member().getIdLong() == member.getIdLong()).findFirst().orElse(null);
    }
}
