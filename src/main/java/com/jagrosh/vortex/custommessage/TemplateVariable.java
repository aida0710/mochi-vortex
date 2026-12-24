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
package com.jagrosh.vortex.custommessage;

/**
 * カスタムメッセージや、レベルアップの通知の文面で使える変数。文面には {user} のように、name を波かっこで囲んで書く。
 */
public enum TemplateVariable
{
    SERVER("server"),
    MEMBER_COUNT("member_count"),
    /** 送信した日付と時刻（サーバーのタイムゾーン） */
    DATE("date"),
    TIME("time"),
    
    /** イベントを起こした人のユーザー名（重複しない方の名前） */
    USER("user"),
    DISPLAY_NAME("display_name"),
    USER_ID("user_id"),
    /** イベントを起こした人へのメンション。本人に通知が届く */
    MENTION("mention"),
    
    /** アカウントを作成した日時と、作成からの期間 */
    CREATED("created"),
    ACCOUNT_AGE("account_age"),
    /** サーバーに参加した日時と、参加からの期間 */
    JOINED("joined"),
    STAY("stay"),
    ROLES("roles"),
    
    CHANNEL("channel"),
    /** 変更・移動の前と後（名前やボイスチャンネル） */
    BEFORE("before"),
    AFTER("after"),
    
    /** 一括削除されたメッセージの数と、そのうち内容を記録できた数 */
    COUNT("count"),
    LOGGED_COUNT("logged_count"),
    
    /** 上がったあとのレベルと、そのときのEXP */
    LEVEL("level"),
    EXP("exp");
    
    public final String name;
    
    TemplateVariable(String name)
    {
        this.name = name;
    }
    
    /**
     * @return 文面に書く形（例: {user}）
     */
    public String placeholder()
    {
        return "{" + name + "}";
    }
    
    /**
     * @return 名前に対応する変数。無ければnull
     */
    public static TemplateVariable ofName(String name)
    {
        for(TemplateVariable variable: values())
            if(variable.name.equals(name))
                return variable;
        return null;
    }
}
