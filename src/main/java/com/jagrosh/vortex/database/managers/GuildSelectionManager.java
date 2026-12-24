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
import com.jagrosh.vortex.utils.FixedCache;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Role;
import org.json.JSONObject;

/**
 * サーバーごとに、ロールやチャンネルを複数選ぶ設定の読み書き。選ばれたもの1つを1行として持つ。
 */
public class GuildSelectionManager extends DataManager
{
    public enum GuildSelection
    {
        /** モデレーションのコマンドを、権限が無くても使えるロール */
        MODERATOR_ROLES("moderatorRoles", 1),
        /** 投稿した人にストライクを付与する、おとりのチャンネル */
        HONEYPOT_CHANNELS("honeypotChannels", 2),
        /** 認証に通った人に付けるロール。1つも無ければ、認証は無効 */
        VERIFICATION_ROLES("verificationRoles", 3),
        /** チャットをEXPとして数えないチャンネル */
        LEVEL_EXCLUDED_CHANNELS("levelExcludedChannels", 4);
        
        /** 書き出しで使う名前 */
        public final String key;
        /** データベースに保存する番号。並べ替えても変わらないよう、順番（ordinal）とは別に持つ */
        public final int id;
        
        GuildSelection(String key, int id)
        {
            this.key = key;
            this.id = id;
        }
    }
    
    public final static SQLColumn<Long> GUILD_ID = new LongColumn("GUILD_ID", false, 0L);
    public final static SQLColumn<Integer> SELECTION_ID = new IntegerColumn("SELECTION_ID", false, 0);
    public final static SQLColumn<Long> ENTITY_ID = new LongColumn("ENTITY_ID", false, 0L);
    
    private record CacheKey(long guildId, GuildSelection selection) {}
    
    private final FixedCache<CacheKey, Set<Long>> cache = new FixedCache<>(Constants.DEFAULT_CACHE_SIZE * GuildSelection.values().length);
    
    public GuildSelectionManager(DatabaseConnector connector)
    {
        super(connector, "GUILD_SELECTIONS");
    }

    @Override
    protected String primaryKey()
    {
        return GUILD_ID + ", " + SELECTION_ID + ", " + ENTITY_ID;
    }
    
    /**
     * @return 選ばれているロールやチャンネルのID。Discordで削除されたものも含む
     */
    public Set<Long> getIds(Guild guild, GuildSelection selection)
    {
        CacheKey key = new CacheKey(guild.getIdLong(), selection);
        Set<Long> cached = cache.get(key);
        if(cached != null)
            return cached;
        Set<Long> ids = read(selectAll(rowsOf(guild, selection)), rs -> 
        {
            Set<Long> found = new LinkedHashSet<>();
            while(rs.next())
                found.add(ENTITY_ID.getValue(rs));
            return Collections.unmodifiableSet(found);
        });
        if(ids == null)
            return Collections.emptySet();
        cache.put(key, ids);
        return ids;
    }
    
    /**
     * @return 選ばれているロールのうち、今もあるもの。Discordでの並び順（上位のロールから）
     */
    public List<Role> getRoles(Guild guild, GuildSelection selection)
    {
        Set<Long> ids = getIds(guild, selection);
        return ids.isEmpty() ? List.of() : guild.getRoles().stream().filter(role -> ids.contains(role.getIdLong())).collect(Collectors.toList());
    }
    
    /**
     * 選ばれているものを入れ替える。同時に保存されて2つの選択が混ざらないよう、1つずつ処理する。
     */
    public synchronized void replace(Guild guild, GuildSelection selection, Collection<Long> entityIds)
    {
        readWrite(selectAll(rowsOf(guild, selection)), rs -> 
        {
            while(rs.next())
                rs.deleteRow();
            for(long entityId: new LinkedHashSet<>(entityIds))
            {
                rs.moveToInsertRow();
                GUILD_ID.updateValue(rs, guild.getIdLong());
                SELECTION_ID.updateValue(rs, selection.id);
                ENTITY_ID.updateValue(rs, entityId);
                rs.insertRow();
            }
        });
        cache.pull(new CacheKey(guild.getIdLong(), selection));
    }
    
    private static String rowsOf(Guild guild, GuildSelection selection)
    {
        return GUILD_ID.is(guild.getIdLong()) + " AND " + SELECTION_ID.is(selection.id);
    }
    
    public JSONObject getSelectionsJson(Guild guild)
    {
        JSONObject json = new JSONObject();
        for(GuildSelection selection: GuildSelection.values())
            json.put(selection.key, getIds(guild, selection));
        return json;
    }
}
