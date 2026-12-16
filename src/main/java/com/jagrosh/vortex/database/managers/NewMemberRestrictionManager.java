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
import com.jagrosh.vortex.Constants;
import com.jagrosh.vortex.automod.NewMemberRestriction;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.utils.FixedCache;
import com.jagrosh.vortex.utils.FormatUtil;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.MessageEmbed.Field;
import org.json.JSONObject;

/**
 * サーバーごとの、新規メンバーの制限の読み書き。有効な制限だけを行として持つ。
 */
public class NewMemberRestrictionManager extends DataManager
{
    private final static String DISPLAY_EMOJI = "🔰"; // 🔰
    private final static int SECONDS_PER_MINUTE = 60;
    
    public final static SQLColumn<Long> GUILD_ID = new LongColumn("GUILD_ID", false, 0L);
    public final static SQLColumn<Integer> RESTRICTION_ID = new IntegerColumn("RESTRICTION_ID", false, 0);
    /** 参加してから禁止する時間（分） */
    public final static SQLColumn<Integer> MINUTES = new IntegerColumn("MINUTES", false, 0);
    
    private final FixedCache<Long, Map<NewMemberRestriction, Integer>> cache = new FixedCache<>(Constants.DEFAULT_CACHE_SIZE);
    
    public NewMemberRestrictionManager(DatabaseConnector connector)
    {
        super(connector, "NEW_MEMBER_RESTRICTIONS");
    }

    @Override
    protected String primaryKey()
    {
        return GUILD_ID + ", " + RESTRICTION_ID;
    }
    
    /**
     * @return 有効な制限と、参加してから禁止する時間（分）
     */
    public Map<NewMemberRestriction, Integer> getMinutes(Guild guild)
    {
        Map<NewMemberRestriction, Integer> cached = cache.get(guild.getIdLong());
        if(cached != null)
            return cached;
        Map<NewMemberRestriction, Integer> minutes = read(selectAll(GUILD_ID.is(guild.getIdLong())), rs -> 
        {
            Map<NewMemberRestriction, Integer> found = new EnumMap<>(NewMemberRestriction.class);
            while(rs.next())
            {
                NewMemberRestriction restriction = NewMemberRestriction.ofId(RESTRICTION_ID.getValue(rs));
                if(restriction != null)
                    found.put(restriction, MINUTES.getValue(rs));
            }
            return Collections.unmodifiableMap(found);
        });
        if(minutes == null)
            return Collections.emptyMap();
        cache.put(guild.getIdLong(), minutes);
        return minutes;
    }
    
    /**
     * 制限を入れ替える。同時に保存されて2つの内容が混ざらないよう、1つずつ処理する。
     *
     * @param minutes 参加してから禁止する時間（分）。0か、入っていない制限は無効にする
     */
    public synchronized void replace(Guild guild, Map<NewMemberRestriction, Integer> minutes)
    {
        readWrite(selectAll(GUILD_ID.is(guild.getIdLong())), rs -> 
        {
            while(rs.next())
                rs.deleteRow();
            for(Map.Entry<NewMemberRestriction, Integer> entry: minutes.entrySet())
            {
                if(entry.getValue() == 0)
                    continue;
                rs.moveToInsertRow();
                GUILD_ID.updateValue(rs, guild.getIdLong());
                RESTRICTION_ID.updateValue(rs, entry.getKey().id);
                MINUTES.updateValue(rs, entry.getValue());
                rs.insertRow();
            }
        });
        cache.pull(guild.getIdLong());
    }
    
    /**
     * @return /settings に出す欄。有効な制限が無ければnull
     */
    public Field getRestrictionsDisplay(Guild guild, Localizer t)
    {
        Map<NewMemberRestriction, Integer> minutes = getMinutes(guild);
        if(minutes.isEmpty())
            return null;
        String lines = minutes.entrySet().stream()
                .map(entry -> t.text("newMember.name." + entry.getKey().key) + ": " + FormatUtil.secondsToTime(entry.getValue() * SECONDS_PER_MINUTE, t))
                .collect(Collectors.joining("\n"));
        return new Field(DISPLAY_EMOJI + " " + t.text("display.newMember.title"), lines, true);
    }
    
    public JSONObject getRestrictionsJson(Guild guild)
    {
        JSONObject json = new JSONObject();
        getMinutes(guild).forEach((restriction, minutes) -> json.put(restriction.key, minutes));
        return json;
    }
}
