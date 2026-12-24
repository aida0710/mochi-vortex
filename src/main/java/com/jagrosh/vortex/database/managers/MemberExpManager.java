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
import com.jagrosh.easysql.columns.LongColumn;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.dv8tion.jda.api.entities.Guild;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * メンバーごとのEXP（数えたチャットの数）の読み書き。レベルは保存せず、EXPと計算式から求める。
 */
public class MemberExpManager extends DataManager
{
    public final static SQLColumn<Long> GUILD_ID = new LongColumn("GUILD_ID", false, 0L);
    public final static SQLColumn<Long> USER_ID = new LongColumn("USER_ID", false, 0L);
    public final static SQLColumn<Long> EXP = new LongColumn("EXP", false, 0L);
    
    /** 増やしたあとのEXPは1以上なので、0は値と重ならない */
    public final static long NOT_SAVED = 0;
    
    public record MemberExp(long userId, long exp) {}
    
    public MemberExpManager(DatabaseConnector connector)
    {
        super(connector, "MEMBER_EXP");
    }

    @Override
    protected String primaryKey()
    {
        return GUILD_ID + ", " + USER_ID;
    }
    
    /**
     * EXPを1増やす。同時に増やして片方が消えないよう、1つずつ処理する。
     *
     * @return 増やしたあとのEXP。データベースに書けなければ NOT_SAVED
     */
    public synchronized long addOne(long guildId, long userId)
    {
        return readWrite(selectAll(GUILD_ID.is(guildId) + " AND " + USER_ID.is(userId)), rs -> 
        {
            if(rs.next())
            {
                long increased = EXP.getValue(rs) + 1;
                EXP.updateValue(rs, increased);
                rs.updateRow();
                return increased;
            }
            rs.moveToInsertRow();
            GUILD_ID.updateValue(rs, guildId);
            USER_ID.updateValue(rs, userId);
            EXP.updateValue(rs, 1L);
            rs.insertRow();
            return 1L;
        }, NOT_SAVED);
    }
    
    public List<MemberExp> findAllByExpDescending(long guildId)
    {
        List<MemberExp> found = read(selectAll(GUILD_ID.is(guildId)), rs -> 
        {
            List<MemberExp> rows = new ArrayList<>();
            while(rs.next())
                rows.add(new MemberExp(USER_ID.getValue(rs), EXP.getValue(rs)));
            return rows;
        }, new ArrayList<>());
        found.sort(Comparator.comparingLong(MemberExp::exp).reversed());
        return found;
    }
    
    public JSONArray getExpJson(Guild guild)
    {
        JSONArray json = new JSONArray();
        findAllByExpDescending(guild.getIdLong()).forEach(row -> json.put(new JSONObject().put("userId", row.userId()).put("exp", row.exp())));
        return json;
    }
}
