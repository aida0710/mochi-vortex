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
import com.jagrosh.easysql.columns.BooleanColumn;
import com.jagrosh.easysql.columns.IntegerColumn;
import com.jagrosh.easysql.columns.LongColumn;
import com.jagrosh.easysql.columns.StringColumn;
import com.jagrosh.vortex.Constants;
import com.jagrosh.vortex.custommessage.MessageTemplate;
import com.jagrosh.vortex.database.managers.GuildSelectionManager.GuildSelection;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.level.LevelFormula;
import com.jagrosh.vortex.level.LevelReward;
import com.jagrosh.vortex.level.LevelSettings;
import com.jagrosh.vortex.level.LevelUpNotification;
import com.jagrosh.vortex.utils.FixedCache;
import java.util.List;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.MessageEmbed.Field;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * レベルの設定の読み書き。サーバー1つを1行として持つ。
 */
public class LevelSettingsManager extends DataManager
{
    private final static String DISPLAY_EMOJI = "📈";
    
    public final static SQLColumn<Long> GUILD_ID = new LongColumn("GUILD_ID", false, 0L, true);
    public final static SQLColumn<Boolean> ENABLED = new BooleanColumn("ENABLED", false, false);
    public final static SQLColumn<Integer> COOLDOWN_SECONDS = new IntegerColumn("COOLDOWN_SECONDS", false, 0);
    public final static SQLColumn<Integer> SQUARE_COEFFICIENT = new IntegerColumn("SQUARE_COEFFICIENT", false, LevelFormula.DEFAULT.squareCoefficient());
    public final static SQLColumn<Integer> LINEAR_COEFFICIENT = new IntegerColumn("LINEAR_COEFFICIENT", false, LevelFormula.DEFAULT.linearCoefficient());
    public final static SQLColumn<Long> NOTIFY_CHANNEL_ID = new LongColumn("NOTIFY_CHANNEL_ID", false, LevelUpNotification.NO_CHANNEL);
    public final static SQLColumn<String> MESSAGE = new StringColumn("MESSAGE", false, LevelUpNotification.STANDARD_MESSAGE, MessageTemplate.MAX_LENGTH);
    public final static SQLColumn<Boolean> REMOVES_PREVIOUS_REWARDS = new BooleanColumn("REMOVES_PREVIOUS_REWARDS", false, false);
    
    private final LevelRewardManager rewards;
    private final GuildSelectionManager selections;
    // チャットのたびに読むので、設定が無いサーバーの分も覚えておく
    private final FixedCache<Long, LevelSettings> cache = new FixedCache<>(Constants.DEFAULT_CACHE_SIZE);
    
    public LevelSettingsManager(DatabaseConnector connector, LevelRewardManager rewards, GuildSelectionManager selections)
    {
        super(connector, "LEVEL_SETTINGS");
        this.rewards = rewards;
        this.selections = selections;
    }
    
    /**
     * @return 保存されている設定。Discordで削除されたロールとチャンネルも含む
     */
    public LevelSettings getSettings(Guild guild)
    {
        LevelSettings cached = cache.get(guild.getIdLong());
        if(cached != null)
            return cached;
        LevelSettings settings = read(selectAll(GUILD_ID.is(guild.getIdLong())), rs -> 
        {
            if(!rs.next())
                return LevelSettings.UNSET;
            return new LevelSettings(ENABLED.getValue(rs), COOLDOWN_SECONDS.getValue(rs), 
                    new LevelFormula(SQUARE_COEFFICIENT.getValue(rs), LINEAR_COEFFICIENT.getValue(rs)), 
                    new LevelUpNotification(NOTIFY_CHANNEL_ID.getValue(rs), MESSAGE.getValue(rs)), rewards.getRewards(guild.getIdLong()), 
                    REMOVES_PREVIOUS_REWARDS.getValue(rs), List.copyOf(selections.getIds(guild, GuildSelection.LEVEL_EXCLUDED_CHANNELS)));
        });
        if(settings == null)
            return LevelSettings.UNSET;
        cache.put(guild.getIdLong(), settings);
        return settings;
    }
    
    /**
     * 同時に保存されて2つの設定が混ざらないよう、1つずつ処理する。
     */
    public synchronized void setSettings(Guild guild, LevelSettings settings)
    {
        readWrite(selectAll(GUILD_ID.is(guild.getIdLong())), rs -> 
        {
            boolean exists = rs.next();
            if(!exists)
            {
                rs.moveToInsertRow();
                GUILD_ID.updateValue(rs, guild.getIdLong());
            }
            ENABLED.updateValue(rs, settings.enabled());
            COOLDOWN_SECONDS.updateValue(rs, settings.cooldownSeconds());
            SQUARE_COEFFICIENT.updateValue(rs, settings.formula().squareCoefficient());
            LINEAR_COEFFICIENT.updateValue(rs, settings.formula().linearCoefficient());
            NOTIFY_CHANNEL_ID.updateValue(rs, settings.notification().channelId());
            MESSAGE.updateValue(rs, settings.notification().message());
            REMOVES_PREVIOUS_REWARDS.updateValue(rs, settings.removesPreviousRewards());
            if(exists)
                rs.updateRow();
            else
                rs.insertRow();
        });
        rewards.replaceRewards(guild.getIdLong(), settings.rewards());
        selections.replace(guild, GuildSelection.LEVEL_EXCLUDED_CHANNELS, settings.excludedChannelIds());
        cache.pull(guild.getIdLong());
    }
    
    /**
     * @return /settings に出す欄。レベルを使っていなければnull
     */
    public Field getSettingsDisplay(Guild guild, Localizer t)
    {
        LevelSettings settings = getSettings(guild);
        if(!settings.enabled())
            return null;
        LevelFormula formula = settings.formula();
        return new Field(DISPLAY_EMOJI + " " + t.text("display.levels.title"), t.text("level.listing.formulaValue", formula.squareCoefficient(), formula.linearCoefficient()) 
                + "\n" + t.text("level.listing.cooldownValue", settings.cooldownSeconds()), true);
    }
    
    /**
     * @return 数えないチャンネルのほかの設定。数えないチャンネルは {@link GuildSelectionManager#getSelectionsJson} に入る
     */
    public JSONObject getSettingsJson(Guild guild)
    {
        LevelSettings settings = getSettings(guild);
        JSONArray rewardsJson = new JSONArray();
        for(LevelReward reward: settings.rewards())
            rewardsJson.put(new JSONObject().put("level", reward.level()).put("roleId", reward.roleId()));
        return new JSONObject()
                .put("enabled", settings.enabled())
                .put("cooldownSeconds", settings.cooldownSeconds())
                .put("squareCoefficient", settings.formula().squareCoefficient())
                .put("linearCoefficient", settings.formula().linearCoefficient())
                .put("notifyChannelId", settings.notification().channelId())
                .put("message", settings.notification().message())
                .put("rewards", rewardsJson)
                .put("removesPreviousRewards", settings.removesPreviousRewards());
    }
}
