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
import com.jagrosh.vortex.custommessage.CustomMessage;
import com.jagrosh.vortex.custommessage.CustomMessageEvent;
import com.jagrosh.vortex.custommessage.MessageTemplate;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.utils.FixedCache;
import java.util.Collections;
import java.util.List;
import java.util.TreeMap;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.MessageEmbed.Field;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * サーバーごとの、カスタムメッセージの登録の読み書き。1件を1行として持つ。
 */
public class CustomMessageManager extends DataManager
{
    private final static String DISPLAY_EMOJI = "💬"; // 💬
    
    public final static SQLColumn<Long> GUILD_ID = new LongColumn("GUILD_ID", false, 0L);
    /** 一覧での順番（0から） */
    public final static SQLColumn<Integer> LIST_INDEX = new IntegerColumn("LIST_INDEX", false, 0);
    public final static SQLColumn<Integer> EVENT_ID = new IntegerColumn("EVENT_ID", false, 0);
    public final static SQLColumn<Long> CHANNEL_ID = new LongColumn("CHANNEL_ID", false, 0L);
    public final static SQLColumn<Boolean> DIRECT_MESSAGE = new BooleanColumn("DIRECT_MESSAGE", false, false);
    public final static SQLColumn<String> TEMPLATE = new StringColumn("TEMPLATE", false, null, MessageTemplate.MAX_LENGTH);
    
    private final FixedCache<Long, List<CustomMessage>> cache = new FixedCache<>(Constants.DEFAULT_CACHE_SIZE);
    
    public CustomMessageManager(DatabaseConnector connector)
    {
        super(connector, "CUSTOM_MESSAGES");
    }

    @Override
    protected String primaryKey()
    {
        return GUILD_ID + ", " + LIST_INDEX;
    }
    
    /**
     * @return 登録された順に並べた一覧
     */
    public List<CustomMessage> getMessages(Guild guild)
    {
        List<CustomMessage> cached = cache.get(guild.getIdLong());
        if(cached != null)
            return cached;
        List<CustomMessage> messages = read(selectAll(GUILD_ID.is(guild.getIdLong())), rs -> 
        {
            TreeMap<Integer, CustomMessage> byIndex = new TreeMap<>();
            while(rs.next())
            {
                CustomMessageEvent event = CustomMessageEvent.ofId(EVENT_ID.getValue(rs));
                if(event != null)
                    byIndex.put(LIST_INDEX.getValue(rs), new CustomMessage(event, CHANNEL_ID.getValue(rs), 
                            DIRECT_MESSAGE.getValue(rs), new MessageTemplate(TEMPLATE.getValue(rs))));
            }
            return List.copyOf(byIndex.values());
        });
        if(messages == null)
            return Collections.emptyList();
        cache.put(guild.getIdLong(), messages);
        return messages;
    }
    
    /**
     * 登録の一覧を入れ替える。同時に保存されて2つの一覧が混ざらないよう、1つずつ処理する。
     */
    public synchronized void replaceMessages(Guild guild, List<CustomMessage> messages)
    {
        readWrite(selectAll(GUILD_ID.is(guild.getIdLong())), rs -> 
        {
            while(rs.next())
                rs.deleteRow();
            for(int i = 0; i < messages.size(); i++)
            {
                CustomMessage message = messages.get(i);
                rs.moveToInsertRow();
                GUILD_ID.updateValue(rs, guild.getIdLong());
                LIST_INDEX.updateValue(rs, i);
                EVENT_ID.updateValue(rs, message.event().id);
                CHANNEL_ID.updateValue(rs, message.channelId());
                DIRECT_MESSAGE.updateValue(rs, message.directMessage());
                TEMPLATE.updateValue(rs, message.template().text());
                rs.insertRow();
            }
        });
        cache.pull(guild.getIdLong());
    }
    
    /**
     * @return /settings に出す欄。登録が無ければnull
     */
    public Field getMessagesDisplay(Guild guild, Localizer t)
    {
        int count = getMessages(guild).size();
        return count == 0 ? null : new Field(DISPLAY_EMOJI + " " + t.text("display.customMessages.title"), t.text("display.customMessages.count", count), true);
    }
    
    public JSONArray getMessagesJson(Guild guild)
    {
        JSONArray json = new JSONArray();
        getMessages(guild).forEach(message -> json.put(new JSONObject()
                .put("event", message.event().key)
                .put("channelId", message.channelId())
                .put("directMessage", message.directMessage())
                .put("template", message.template().text())));
        return json;
    }
}
