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
import com.jagrosh.vortex.forum.ForumFlow;
import com.jagrosh.vortex.forum.ForumNotifications;
import com.jagrosh.vortex.forum.ForumQuestion;
import com.jagrosh.vortex.forum.ForumQuestionnaire;
import com.jagrosh.vortex.forum.ForumStatus;
import com.jagrosh.vortex.forum.ForumSupport;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.utils.FixedCache;
import com.jagrosh.vortex.utils.FormatUtil;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.MessageEmbed.Field;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * フォーラムの対応管理の設定の読み書き。フォーラム1つを1行として持つ。
 */
public class ForumSupportManager extends DataManager
{
    private final static String DISPLAY_EMOJI = "🗂️";
    private final static String ROLE_ID_SEPARATOR = ",";
    // 選べるロールは10個まで（GuildConfigService.MAX_SELECTED）で、IDは長くても20桁。区切りを含めて収まる長さ
    private final static int ROLE_IDS_LENGTH = 255;
    
    public final static SQLColumn<Long> GUILD_ID = new LongColumn("GUILD_ID", false, 0L);
    public final static SQLColumn<Long> FORUM_ID = new LongColumn("FORUM_ID", false, 0L);
    public final static SQLColumn<Boolean> ENABLED = new BooleanColumn("ENABLED", false, false);
    /** 対応するロールのIDを、ROLE_ID_SEPARATOR でつないだもの */
    public final static SQLColumn<String> STAFF_ROLE_IDS = new StringColumn("STAFF_ROLE_IDS", false, "", ROLE_IDS_LENGTH);
    public final static SQLColumn<Long> NOTIFY_CHANNEL_ID = new LongColumn("NOTIFY_CHANNEL_ID", false, ForumNotifications.NO_CHANNEL);
    public final static SQLColumn<Integer> DIGEST_HOUR = new IntegerColumn("DIGEST_HOUR", false, ForumNotifications.NO_DIGEST);
    public final static SQLColumn<Long> OPENED_TAG_ID = new LongColumn("OPENED_TAG_ID", false, ForumSupport.NO_STATUS);
    public final static SQLColumn<Long> STAFF_REPLIED_TAG_ID = new LongColumn("STAFF_REPLIED_TAG_ID", false, ForumSupport.NO_STATUS);
    public final static SQLColumn<Long> RESOLVED_TAG_ID = new LongColumn("RESOLVED_TAG_ID", false, ForumSupport.NO_STATUS);
    public final static SQLColumn<Integer> INACTIVE_DAYS = new IntegerColumn("INACTIVE_DAYS", false, 0);
    public final static SQLColumn<Boolean> REOPENS = new BooleanColumn("REOPENS", false, false);
    public final static SQLColumn<String> QUESTIONNAIRE_TITLE = new StringColumn("QUESTIONNAIRE_TITLE", false, "", ForumQuestionnaire.MAX_TITLE_LENGTH);
    
    private final ForumStatusManager statuses;
    private final ForumQuestionManager questions;
    private final FixedCache<Long, Map<Long, ForumSupport>> cache = new FixedCache<>(Constants.DEFAULT_CACHE_SIZE);
    
    public ForumSupportManager(DatabaseConnector connector, ForumStatusManager statuses, ForumQuestionManager questions)
    {
        super(connector, "FORUM_SUPPORTS");
        this.statuses = statuses;
        this.questions = questions;
    }

    @Override
    protected String primaryKey()
    {
        return GUILD_ID + ", " + FORUM_ID;
    }
    
    /**
     * @return フォーラムのIDから、保存されている設定への対応。Discordで削除されたフォーラムの設定も含む
     */
    public Map<Long, ForumSupport> getSupports(Guild guild)
    {
        Map<Long, ForumSupport> cached = cache.get(guild.getIdLong());
        if(cached != null)
            return cached;
        Map<Long, ForumSupport> supports = read(selectAll(GUILD_ID.is(guild.getIdLong())), rs -> 
        {
            Map<Long, ForumSupport> found = new LinkedHashMap<>();
            while(rs.next())
            {
                long forumId = FORUM_ID.getValue(rs);
                ForumFlow flow = new ForumFlow(OPENED_TAG_ID.getValue(rs), STAFF_REPLIED_TAG_ID.getValue(rs), RESOLVED_TAG_ID.getValue(rs), 
                        INACTIVE_DAYS.getValue(rs), REOPENS.getValue(rs));
                found.put(forumId, new ForumSupport(forumId, ENABLED.getValue(rs), parseRoleIds(STAFF_ROLE_IDS.getValue(rs)), 
                        new ForumNotifications(NOTIFY_CHANNEL_ID.getValue(rs), DIGEST_HOUR.getValue(rs)), statuses.getStatuses(forumId), flow, 
                        new ForumQuestionnaire(QUESTIONNAIRE_TITLE.getValue(rs), questions.getQuestions(forumId))));
            }
            return Collections.unmodifiableMap(found);
        });
        if(supports == null)
            return Collections.emptyMap();
        cache.put(guild.getIdLong(), supports);
        return supports;
    }
    
    /**
     * フォーラム1つ分の設定を保存する。同時に保存されて2つの設定が混ざらないよう、1つずつ処理する。
     */
    public synchronized void setSupport(Guild guild, ForumSupport support)
    {
        readWrite(selectAll(GUILD_ID.is(guild.getIdLong()) + " AND " + FORUM_ID.is(support.forumId())), rs -> 
        {
            boolean exists = rs.next();
            if(!exists)
            {
                rs.moveToInsertRow();
                GUILD_ID.updateValue(rs, guild.getIdLong());
                FORUM_ID.updateValue(rs, support.forumId());
            }
            ENABLED.updateValue(rs, support.enabled());
            STAFF_ROLE_IDS.updateValue(rs, support.staffRoleIds().stream().map(String::valueOf).collect(Collectors.joining(ROLE_ID_SEPARATOR)));
            NOTIFY_CHANNEL_ID.updateValue(rs, support.notifications().channelId());
            DIGEST_HOUR.updateValue(rs, support.notifications().digestHour());
            OPENED_TAG_ID.updateValue(rs, support.flow().openedTagId());
            STAFF_REPLIED_TAG_ID.updateValue(rs, support.flow().staffRepliedTagId());
            RESOLVED_TAG_ID.updateValue(rs, support.flow().resolvedTagId());
            INACTIVE_DAYS.updateValue(rs, support.flow().inactiveDays());
            REOPENS.updateValue(rs, support.flow().reopens());
            QUESTIONNAIRE_TITLE.updateValue(rs, support.questionnaire().title());
            if(exists)
                rs.updateRow();
            else
                rs.insertRow();
        });
        statuses.replaceStatuses(support.forumId(), support.statuses());
        questions.replaceQuestions(support.forumId(), support.questionnaire().questions());
        cache.pull(guild.getIdLong());
    }
    
    private static List<Long> parseRoleIds(String joined)
    {
        return Stream.of(joined.split(ROLE_ID_SEPARATOR)).filter(id -> !id.isEmpty()).map(Long::valueOf).collect(Collectors.toUnmodifiableList());
    }
    
    /**
     * @return /settings に出す欄。対応を管理しているフォーラムが無ければnull
     */
    public Field getSupportsDisplay(Guild guild, Localizer t)
    {
        List<Long> enabledForumIds = getSupports(guild).values().stream()
                .filter(support -> support.enabled() && guild.getForumChannelById(support.forumId()) != null)
                .map(ForumSupport::forumId)
                .collect(Collectors.toList());
        return enabledForumIds.isEmpty() ? null 
                : new Field(DISPLAY_EMOJI + " " + t.text("display.forumSupports.title"), FormatUtil.mentionChannels(enabledForumIds), true);
    }
    
    public JSONArray getSupportsJson(Guild guild)
    {
        JSONArray json = new JSONArray();
        getSupports(guild).values().forEach(support -> json.put(new JSONObject()
                .put("forumId", support.forumId())
                .put("enabled", support.enabled())
                .put("staffRoleIds", support.staffRoleIds())
                .put("notifyChannelId", support.notifications().channelId())
                .put("digestHour", support.notifications().digestHour())
                .put("statuses", statusesJson(support.statuses()))
                .put("openedTagId", support.flow().openedTagId())
                .put("staffRepliedTagId", support.flow().staffRepliedTagId())
                .put("resolvedTagId", support.flow().resolvedTagId())
                .put("inactiveDays", support.flow().inactiveDays())
                .put("reopens", support.flow().reopens())
                .put("questionnaireTitle", support.questionnaire().title())
                .put("questions", questionsJson(support.questionnaire().questions()))));
        return json;
    }
    
    private static JSONArray questionsJson(List<ForumQuestion> questions)
    {
        JSONArray json = new JSONArray();
        questions.forEach(question -> json.put(new JSONObject()
                .put("label", question.label())
                .put("options", question.options())
                .put("tagIds", question.tagIds())));
        return json;
    }
    
    private static JSONArray statusesJson(List<ForumStatus> statuses)
    {
        JSONArray json = new JSONArray();
        statuses.forEach(status -> json.put(new JSONObject()
                .put("tagId", status.tagId())
                .put("buttonStyle", status.buttonStyle().key)
                .put("requiresReason", status.requiresReason())
                .put("notifies", status.notifies())
                .put("closes", status.closes())));
        return json;
    }
}
