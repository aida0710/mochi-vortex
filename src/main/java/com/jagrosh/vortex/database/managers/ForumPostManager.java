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
import com.jagrosh.easysql.columns.InstantColumn;
import com.jagrosh.easysql.columns.LongColumn;
import com.jagrosh.vortex.forum.ForumPost;
import com.jagrosh.vortex.forum.ForumSupport;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 対応を管理しているフォーラムの投稿の、状態の読み書き。
 * 投稿がアーカイブされてJDAのキャッシュから外れても、Botを再起動しても、発言が止まった日数を数え続けられるように保存する。
 */
public class ForumPostManager extends DataManager
{
    public final static SQLColumn<Long> POST_ID = new LongColumn("POST_ID", false, 0L);
    public final static SQLColumn<Long> GUILD_ID = new LongColumn("GUILD_ID", false, 0L);
    public final static SQLColumn<Long> FORUM_ID = new LongColumn("FORUM_ID", false, 0L);
    public final static SQLColumn<Long> POSTER_ID = new LongColumn("POSTER_ID", false, 0L);
    public final static SQLColumn<Long> PANEL_MESSAGE_ID = new LongColumn("PANEL_MESSAGE_ID", false, 0L);
    public final static SQLColumn<Long> STATUS_TAG_ID = new LongColumn("STATUS_TAG_ID", false, ForumSupport.NO_STATUS);
    /** 秒の単位で保存される */
    public final static SQLColumn<Instant> SILENT_SINCE = new InstantColumn("SILENT_SINCE", false, Instant.EPOCH);
    public final static SQLColumn<Boolean> STAFF_SPOKE_LAST = new BooleanColumn("STAFF_SPOKE_LAST", false, false);
    public final static SQLColumn<Boolean> ASKED_POSTER = new BooleanColumn("ASKED_POSTER", false, false);
    
    public ForumPostManager(DatabaseConnector connector)
    {
        super(connector, "FORUM_POSTS");
    }

    @Override
    protected String primaryKey()
    {
        return POST_ID.name;
    }
    
    /**
     * @return 対応を管理していない投稿ならnull
     */
    public ForumPost find(long postId)
    {
        return read(selectAll(POST_ID.is(postId)), rs -> rs.next() ? readPost(rs) : null);
    }
    
    /**
     * @param inactiveBefore 発言の止まった時刻がこれ以前の投稿を探す
     */
    public List<ForumPost> findInactive(long forumId, long statusTagId, Instant inactiveBefore)
    {
        return findAll(FORUM_ID.is(forumId) + " AND " + STATUS_TAG_ID.is(statusTagId) 
                + " AND " + SILENT_SINCE.isLessThan(inactiveBefore.getEpochSecond() + 1));
    }
    
    /**
     * @return 最後の発言が、対応するロールのメンバーではない投稿
     */
    public List<ForumPost> findWithoutStaffReply(long forumId)
    {
        return findAll(FORUM_ID.is(forumId) + " AND " + STAFF_SPOKE_LAST + " = FALSE");
    }
    
    private List<ForumPost> findAll(String condition)
    {
        return read(selectAll(condition), rs -> 
        {
            List<ForumPost> found = new ArrayList<>();
            while(rs.next())
                found.add(readPost(rs));
            return found;
        }, List.of());
    }
    
    public void save(ForumPost post)
    {
        readWrite(selectAll(POST_ID.is(post.postId())), rs -> 
        {
            boolean exists = rs.next();
            if(!exists)
            {
                rs.moveToInsertRow();
                POST_ID.updateValue(rs, post.postId());
            }
            GUILD_ID.updateValue(rs, post.guildId());
            FORUM_ID.updateValue(rs, post.forumId());
            POSTER_ID.updateValue(rs, post.posterId());
            PANEL_MESSAGE_ID.updateValue(rs, post.panelMessageId());
            STATUS_TAG_ID.updateValue(rs, post.statusTagId());
            SILENT_SINCE.updateValue(rs, post.silentSince());
            STAFF_SPOKE_LAST.updateValue(rs, post.staffSpokeLast());
            ASKED_POSTER.updateValue(rs, post.askedPoster());
            if(exists)
                rs.updateRow();
            else
                rs.insertRow();
        });
    }
    
    public void delete(long postId)
    {
        deleteRows(POST_ID.is(postId));
    }
    
    /**
     * フォーラムごと削除されたときは、中の投稿の削除は1件ずつ届かないので、まとめて消す。
     */
    public void deleteAllIn(long forumId)
    {
        deleteRows(FORUM_ID.is(forumId));
    }
    
    private void deleteRows(String condition)
    {
        readWrite(selectAll(condition), rs -> 
        {
            while(rs.next())
                rs.deleteRow();
        });
    }
    
    private static ForumPost readPost(ResultSet rs) throws SQLException
    {
        return new ForumPost(GUILD_ID.getValue(rs), FORUM_ID.getValue(rs), POST_ID.getValue(rs), POSTER_ID.getValue(rs), 
                PANEL_MESSAGE_ID.getValue(rs), STATUS_TAG_ID.getValue(rs), SILENT_SINCE.getValue(rs), 
                STAFF_SPOKE_LAST.getValue(rs), ASKED_POSTER.getValue(rs));
    }
}
