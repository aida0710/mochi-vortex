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
package com.jagrosh.vortex.automod;

import java.util.regex.Pattern;
import net.dv8tion.jda.api.entities.Message;

/**
 * 参加してから一定の時間が経つまで禁止する、メッセージの内容。どれも既定では禁止せず、サーバーごとに時間を決めて有効にする。
 */
public enum NewMemberRestriction
{
    /** すべてのメッセージ */
    MESSAGES("messages", 1),
    /** リンク（http:// の付かない招待リンクを含む） */
    LINKS("links", 2),
    ATTACHMENTS("attachments", 3),
    /** ユーザー、ロール、@everyone、@here へのメンション。返信に付く通知は含まない */
    MENTIONS("mentions", 4);
    
    /** 指定できる最長の時間。30日 */
    public final static int MAX_MINUTES = 30*24*60;
    
    private final static Pattern MENTION = Pattern.compile("<@[!&]?\\d+>|@everyone|@here");
    
    /** APIのキーと、文言のキーに使う名前 */
    public final String key;
    /** データベースに保存する番号。並べ替えても変わらないよう、順番（ordinal）とは別に持つ */
    public final int id;
    
    NewMemberRestriction(String key, int id)
    {
        this.key = key;
        this.id = id;
    }
    
    /**
     * @param text メッセージの本文
     */
    public boolean matches(Message message, String text)
    {
        return switch(this)
        {
            case MESSAGES -> true;
            case LINKS -> containsLink(text);
            case ATTACHMENTS -> !message.getAttachments().isEmpty();
            case MENTIONS -> containsMention(text);
        };
    }
    
    static boolean containsLink(String text)
    {
        return SpamDetectors.containsLink(text) || AutoMod.INVITES.matcher(text).find();
    }
    
    static boolean containsMention(String text)
    {
        return MENTION.matcher(text).find();
    }
    
    /**
     * @return key に対応する制限。無ければnull
     */
    public static NewMemberRestriction ofKey(String key)
    {
        for(NewMemberRestriction restriction: values())
            if(restriction.key.equals(key))
                return restriction;
        return null;
    }
    
    /**
     * @return データベースの番号に対応する制限。無ければnull
     */
    public static NewMemberRestriction ofId(int id)
    {
        for(NewMemberRestriction restriction: values())
            if(restriction.id == id)
                return restriction;
        return null;
    }
}
