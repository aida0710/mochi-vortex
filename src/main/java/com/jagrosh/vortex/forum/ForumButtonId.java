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
package com.jagrosh.vortex.forum;

/**
 * フォーラムの投稿に付けるボタンと、そこから開くモーダルのID。どの投稿かは、押されたチャンネルから分かるので入れない。
 */
public final class ForumButtonId
{
    /** ステータスを変えるボタンとモーダルのIDは、これで始める */
    public final static String PREFIX = "forum-post:";
    /** 投稿者への質問の回答ボタンと、回答の入力画面。ステータスの変更とは別に受け取るので、PREFIX では始めない */
    public final static String ANSWER = "forum-answer";
    /** 「解決した」ボタン */
    public final static String RESOLVE = PREFIX + "resolve";
    private final static String STATUS_PREFIX = PREFIX + "status:";
    private final static String REASON_PREFIX = PREFIX + "reason:";
    
    private ForumButtonId() {}
    
    public static String ofStatus(long tagId)
    {
        return STATUS_PREFIX + tagId;
    }
    
    /**
     * @return ステータスを変える理由を入力するモーダルのID
     */
    public static String ofReason(long tagId)
    {
        return REASON_PREFIX + tagId;
    }
    
    /**
     * @param id {@link #ofStatus} か {@link #ofReason} で作ったID
     */
    public static long tagId(String id)
    {
        return Long.parseLong(id.substring(id.lastIndexOf(':') + 1));
    }
}
