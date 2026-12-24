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
import com.jagrosh.vortex.forum.ForumButtonStyle;
import com.jagrosh.vortex.forum.ForumStatus;
import java.util.List;
import java.util.TreeMap;

/**
 * フォーラムごとの、ステータスとして使うタグの読み書き。1つのタグを1行として持つ。
 * フォーラムの設定の一部なので、{@link ForumSupportManager} から使う。
 */
public class ForumStatusManager extends DataManager
{
    public final static SQLColumn<Long> FORUM_ID = new LongColumn("FORUM_ID", false, 0L);
    /** ボタンの並び順（0から） */
    public final static SQLColumn<Integer> LIST_INDEX = new IntegerColumn("LIST_INDEX", false, 0);
    public final static SQLColumn<Long> TAG_ID = new LongColumn("TAG_ID", false, 0L);
    public final static SQLColumn<Integer> BUTTON_STYLE = new IntegerColumn("BUTTON_STYLE", false, ForumButtonStyle.SECONDARY.id());
    public final static SQLColumn<Boolean> REQUIRES_REASON = new BooleanColumn("REQUIRES_REASON", false, false);
    public final static SQLColumn<Boolean> NOTIFIES = new BooleanColumn("NOTIFIES", false, false);
    public final static SQLColumn<Boolean> CLOSES = new BooleanColumn("CLOSES", false, false);
    
    public ForumStatusManager(DatabaseConnector connector)
    {
        super(connector, "FORUM_STATUSES");
    }

    @Override
    protected String primaryKey()
    {
        return FORUM_ID + ", " + LIST_INDEX;
    }
    
    List<ForumStatus> getStatuses(long forumId)
    {
        return read(selectAll(FORUM_ID.is(forumId)), rs -> 
        {
            TreeMap<Integer, ForumStatus> byIndex = new TreeMap<>();
            while(rs.next())
                byIndex.put(LIST_INDEX.getValue(rs), new ForumStatus(TAG_ID.getValue(rs), ForumButtonStyle.ofId(BUTTON_STYLE.getValue(rs)), 
                        REQUIRES_REASON.getValue(rs), NOTIFIES.getValue(rs), CLOSES.getValue(rs)));
            return List.copyOf(byIndex.values());
        }, List.of());
    }
    
    void replaceStatuses(long forumId, List<ForumStatus> statuses)
    {
        readWrite(selectAll(FORUM_ID.is(forumId)), rs -> 
        {
            while(rs.next())
                rs.deleteRow();
            for(int i = 0; i < statuses.size(); i++)
            {
                ForumStatus status = statuses.get(i);
                rs.moveToInsertRow();
                FORUM_ID.updateValue(rs, forumId);
                LIST_INDEX.updateValue(rs, i);
                TAG_ID.updateValue(rs, status.tagId());
                BUTTON_STYLE.updateValue(rs, status.buttonStyle().id());
                REQUIRES_REASON.updateValue(rs, status.requiresReason());
                NOTIFIES.updateValue(rs, status.notifies());
                CLOSES.updateValue(rs, status.closes());
                rs.insertRow();
            }
        });
    }
}
