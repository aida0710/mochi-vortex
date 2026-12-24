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

import java.util.List;
import java.util.stream.Collectors;
import org.junit.Test;
import static com.jagrosh.vortex.level.LevelStandIn.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.when;

public class LevelRankingTest
{
    @Test
    public void membersWithTheSameExpShareARankAndAbsentMembersAreSkipped() throws Exception
    {
        try(LevelStandIn discord = new LevelStandIn("vortex-level-ranking"))
        {
            addExp(discord, 1, 5);
            addExp(discord, 2, 3);
            addExp(discord, 3, 3);
            addExp(discord, 4, 1);
            addExp(discord, 5, 9);
            when(discord.guild.getMemberById(5L)).thenReturn(null);
            LevelRanking ranking = LevelRanking.of(discord.guild, discord.database.memberExp);
            assertEquals(List.of(1, 2, 2, 4), ranking.top(10).stream().map(LevelRanking.Entry::rank).collect(Collectors.toList()));
            assertEquals(2, ranking.top(2).size());
            assertEquals(4, ranking.entryOf(discord.guild.getMemberById(4L)).rank());
            assertNull(ranking.entryOf(discord.member));
        }
    }
    
    private static void addExp(LevelStandIn discord, long userId, int exp)
    {
        discord.member(userId);
        for(int i = 0; i < exp; i++)
            discord.database.memberExp.addOne(GUILD_ID, userId);
    }
}
