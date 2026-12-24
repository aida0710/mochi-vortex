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
package com.jagrosh.vortex.database.managers;

import com.jagrosh.easysql.DataManager;
import com.jagrosh.easysql.DatabaseConnector;
import com.jagrosh.easysql.SQLColumn;
import com.jagrosh.easysql.columns.IntegerColumn;
import com.jagrosh.easysql.columns.LongColumn;
import com.jagrosh.vortex.level.LevelReward;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * レベルに届いたメンバーに付けるロールの読み書き。1つのロールを1行として持つ。
 * レベルの設定の一部なので、{@link LevelSettingsManager} から使う。
 */
public class LevelRewardManager extends DataManager
{
    public final static SQLColumn<Long> GUILD_ID = new LongColumn("GUILD_ID", false, 0L);
    public final static SQLColumn<Long> ROLE_ID = new LongColumn("ROLE_ID", false, 0L);
    public final static SQLColumn<Integer> REQUIRED_LEVEL = new IntegerColumn("REQUIRED_LEVEL", false, 0);
    
    public LevelRewardManager(DatabaseConnector connector)
    {
        super(connector, "LEVEL_REWARDS");
    }

    @Override
    protected String primaryKey()
    {
        return GUILD_ID + ", " + ROLE_ID;
    }
    
    /**
     * @return レベルの低い順
     */
    List<LevelReward> getRewards(long guildId)
    {
        List<LevelReward> rewards = read(selectAll(GUILD_ID.is(guildId)), rs -> 
        {
            List<LevelReward> found = new ArrayList<>();
            while(rs.next())
                found.add(new LevelReward(REQUIRED_LEVEL.getValue(rs), ROLE_ID.getValue(rs)));
            return found;
        }, new ArrayList<>());
        rewards.sort(Comparator.comparingInt(LevelReward::level).thenComparingLong(LevelReward::roleId));
        return List.copyOf(rewards);
    }
    
    void replaceRewards(long guildId, List<LevelReward> rewards)
    {
        readWrite(selectAll(GUILD_ID.is(guildId)), rs -> 
        {
            while(rs.next())
                rs.deleteRow();
            for(LevelReward reward: rewards)
            {
                rs.moveToInsertRow();
                GUILD_ID.updateValue(rs, guildId);
                ROLE_ID.updateValue(rs, reward.roleId());
                REQUIRED_LEVEL.updateValue(rs, reward.level());
                rs.insertRow();
            }
        });
    }
}
