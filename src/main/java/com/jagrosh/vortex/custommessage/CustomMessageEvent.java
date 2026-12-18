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

import com.jagrosh.vortex.i18n.Localizer;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import static com.jagrosh.vortex.custommessage.TemplateVariable.*;

/**
 * カスタムメッセージを送るきっかけになるイベントと、その文面で使える変数。
 * モデレーションログの行はBotが読み戻す（/reason など）ので、ここには入れない。
 */
public enum CustomMessageEvent
{
    MEMBER_JOIN("memberJoin", 1, true, CREATED, ACCOUNT_AGE),
    MEMBER_LEAVE("memberLeave", 2, true, CREATED, ACCOUNT_AGE, JOINED, STAY, ROLES),
    NAME_CHANGE("nameChange", 3, true, BEFORE, AFTER),
    DISPLAY_NAME_CHANGE("displayNameChange", 4, true, BEFORE, AFTER),
    /** 編集前と編集後の本文を、埋め込みで付ける */
    MESSAGE_EDIT("messageEdit", 5, true, CHANNEL),
    /** 削除された本文を、埋め込みで付ける */
    MESSAGE_DELETE("messageDelete", 6, true, CHANNEL),
    /** 削除された本文を、テキストファイルで付ける。複数の人のメッセージを含むので、ユーザーの変数は無い */
    MESSAGE_BULK_DELETE("messageBulkDelete", 7, false, CHANNEL, COUNT, LOGGED_COUNT),
    VOICE_JOIN("voiceJoin", 8, true, CHANNEL),
    VOICE_MOVE("voiceMove", 9, true, BEFORE, AFTER),
    VOICE_LEAVE("voiceLeave", 10, true, CHANNEL),
    /** 変更前と変更後のアバターを、画像で付ける */
    AVATAR_CHANGE("avatarChange", 11, true),
    /** AutoModが、リンクの転送先に招待リンクや紹介リンクを見つけたとき。転送の経路を、埋め込みで付ける */
    LINK_REDIRECT("linkRedirect", 12, true, CHANNEL);
    
    /** APIのキーと、文言のキーに使う名前 */
    public final String key;
    /** データベースに保存する番号。並べ替えても変わらないよう、順番（ordinal）とは別に持つ */
    public final int id;
    /** このイベントの文面で使える変数 */
    public final Set<TemplateVariable> variables;
    
    /**
     * @param hasUser      イベントを起こした人が1人に決まるならtrue（ユーザーの変数を使える）
     * @param ownVariables どのイベントでも使える変数とユーザーの変数のほかに、このイベントで使える変数
     */
    CustomMessageEvent(String key, int id, boolean hasUser, TemplateVariable... ownVariables)
    {
        this.key = key;
        this.id = id;
        Set<TemplateVariable> usable = EnumSet.of(SERVER, MEMBER_COUNT, DATE, TIME);
        if(hasUser)
            Collections.addAll(usable, USER, DISPLAY_NAME, USER_ID, MENTION);
        Collections.addAll(usable, ownVariables);
        this.variables = Collections.unmodifiableSet(usable);
    }
    
    /**
     * @param t サーバーのBotの言語
     * @return 登録を追加したときに入れておく文面。標準のログの文面にも使う
     */
    public MessageTemplate initialTemplate(Localizer t)
    {
        return new MessageTemplate(t.text("custommessage.initial." + key));
    }
    
    /**
     * @return key に対応するイベント。無ければnull
     */
    public static CustomMessageEvent ofKey(String key)
    {
        for(CustomMessageEvent event: values())
            if(event.key.equals(key))
                return event;
        return null;
    }
    
    /**
     * @return データベースの番号に対応するイベント。無ければnull
     */
    public static CustomMessageEvent ofId(int id)
    {
        for(CustomMessageEvent event: values())
            if(event.id == id)
                return event;
        return null;
    }
}
