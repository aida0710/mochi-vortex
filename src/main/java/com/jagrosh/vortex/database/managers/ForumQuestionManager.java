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
import com.jagrosh.easysql.columns.StringColumn;
import com.jagrosh.vortex.forum.ForumQuestion;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * フォーラムごとの、投稿者への質問の読み書き。1つの質問を1行として持つ。
 * フォーラムの設定の一部なので、{@link ForumSupportManager} から使う。
 */
public class ForumQuestionManager extends DataManager
{
    // 選択肢は1行に1つ書くので、選択肢の中に改行は入らない（ForumQuestion.ofInput）
    private final static String OPTION_SEPARATOR = "\n";
    private final static String TAG_ID_SEPARATOR = ",";
    private final static long NO_TAG = 0;
    // 符号なし64ビットのIDの、最大の桁数
    private final static int MAX_ID_LENGTH = 20;
    private final static int TAG_IDS_LENGTH = ForumQuestion.MAX_OPTIONS * (MAX_ID_LENGTH + TAG_ID_SEPARATOR.length());
    private final static int OPTIONS_LENGTH = ForumQuestion.MAX_OPTIONS * (ForumQuestion.MAX_OPTION_LENGTH + OPTION_SEPARATOR.length());
    
    public final static SQLColumn<Long> FORUM_ID = new LongColumn("FORUM_ID", false, 0L);
    /** 質問の並び順（0から） */
    public final static SQLColumn<Integer> LIST_INDEX = new IntegerColumn("LIST_INDEX", false, 0);
    public final static SQLColumn<String> LABEL = new StringColumn("LABEL", false, "", ForumQuestion.MAX_LABEL_LENGTH);
    /** 選択肢を、OPTION_SEPARATOR でつないだもの */
    public final static SQLColumn<String> OPTIONS = new StringColumn("OPTIONS", false, "", OPTIONS_LENGTH);
    /**
     * 回答に選ばれたときに付けるタグのIDを、選択肢の順に TAG_ID_SEPARATOR でつないだもの。付けない選択肢は NO_TAG。
     * どれにも付けないならnull（あとから追加した列なので、それより前に保存された質問でもnullになる）
     */
    public final static SQLColumn<String> OPTION_TAG_IDS = new StringColumn("OPTION_TAG_IDS", true, null, TAG_IDS_LENGTH);
    
    public ForumQuestionManager(DatabaseConnector connector)
    {
        super(connector, "FORUM_QUESTIONS");
    }

    @Override
    protected String primaryKey()
    {
        return FORUM_ID + ", " + LIST_INDEX;
    }
    
    List<ForumQuestion> getQuestions(long forumId)
    {
        return read(selectAll(FORUM_ID.is(forumId)), rs -> 
        {
            TreeMap<Integer, ForumQuestion> byIndex = new TreeMap<>();
            while(rs.next())
            {
                ForumQuestion question = ForumQuestion.ofInput(LABEL.getValue(rs), List.of(OPTIONS.getValue(rs)));
                byIndex.put(LIST_INDEX.getValue(rs), question.withTags(parseTagIds(question.options(), OPTION_TAG_IDS.getValue(rs))));
            }
            return List.copyOf(byIndex.values());
        }, List.of());
    }
    
    void replaceQuestions(long forumId, List<ForumQuestion> questions)
    {
        readWrite(selectAll(FORUM_ID.is(forumId)), rs -> 
        {
            while(rs.next())
                rs.deleteRow();
            for(int i = 0; i < questions.size(); i++)
            {
                rs.moveToInsertRow();
                FORUM_ID.updateValue(rs, forumId);
                LIST_INDEX.updateValue(rs, i);
                LABEL.updateValue(rs, questions.get(i).label());
                OPTIONS.updateValue(rs, String.join(OPTION_SEPARATOR, questions.get(i).options()));
                OPTION_TAG_IDS.updateValue(rs, joinTagIds(questions.get(i)));
                rs.insertRow();
            }
        });
    }
    
    /**
     * @return どの選択肢にもタグを付けないならnull
     */
    private static String joinTagIds(ForumQuestion question)
    {
        if(question.tagIds().isEmpty())
            return null;
        return question.options().stream().map(option -> Long.toString(question.tagIds().getOrDefault(option, NO_TAG))).collect(Collectors.joining(TAG_ID_SEPARATOR));
    }
    
    /**
     * @param joined どの選択肢にもタグを付けないならnull
     */
    private static Map<String,Long> parseTagIds(List<String> options, String joined)
    {
        Map<String,Long> tagIds = new HashMap<>();
        if(joined == null)
            return tagIds;
        String[] ids = joined.split(TAG_ID_SEPARATOR);
        for(int i = 0; i < ids.length; i++)
            if(Long.parseLong(ids[i]) != NO_TAG)
                tagIds.put(options.get(i), Long.valueOf(ids[i]));
        return tagIds;
    }
}
