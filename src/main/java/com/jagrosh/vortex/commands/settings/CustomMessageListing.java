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
package com.jagrosh.vortex.commands.settings;

import com.jagrosh.vortex.custommessage.CustomMessage;
import com.jagrosh.vortex.custommessage.CustomMessageEvent;
import com.jagrosh.vortex.custommessage.MessageTemplate;
import com.jagrosh.vortex.i18n.Localizer;
import java.util.List;
import java.util.regex.Pattern;

/**
 * カスタムメッセージの登録を、Discordの返事に載せる文にする。
 */
final class CustomMessageListing
{
    /** 一覧の1件に出す、文面の抜粋の長さ。30件を並べても、埋め込みの説明の上限（4096字）に収まるようにする */
    final static int PREVIEW_LENGTH = 40;
    // 抜粋はインラインコードに入れるので、中のバッククォートは似た形の別の文字に替える
    private final static String BACKTICK = "`";
    private final static String BACKTICK_LOOKALIKE = "ˋ";
    private final static String CODE_FENCE = "```";
    // コードブロックの中でバッククォートが続くと ``` でブロックが閉じるので、続くバッククォートの間に幅の無い文字を挟む。
    // 1つずつのバッククォート（`[{time}]` など）は変えないので、ふつうの文面は写してそのまま使える
    private final static Pattern CONSECUTIVE_BACKTICK = Pattern.compile("`(?=`)");
    private final static String ZERO_WIDTH_SPACE = "\u200b";
    
    private CustomMessageListing() {}
    
    /**
     * @return 1行目に番号・イベント・送信先、2行目に文面の抜粋を並べた一覧
     */
    static String list(List<CustomMessage> messages, Localizer t)
    {
        StringBuilder text = new StringBuilder();
        for(int i = 0; i < messages.size(); i++)
        {
            CustomMessage message = messages.get(i);
            text.append(summary(i + 1, message, t)).append("\n\u3000")
                    .append(BACKTICK).append(preview(message.template())).append(BACKTICK).append("\n");
        }
        return text.toString().trim();
    }
    
    /**
     * @param number 何件目の登録か
     * @return 「`3.` メッセージの編集 → #log」の形の1行
     */
    static String summary(int number, CustomMessage message, Localizer t)
    {
        return BACKTICK + number + "." + BACKTICK + " " + eventName(message.event(), t) + " → " + destination(message, t);
    }
    
    static String eventName(CustomMessageEvent event, Localizer t)
    {
        return t.text("custommessage.event." + event.key);
    }
    
    /**
     * @return チャンネルのメンション（Discordではチャンネル名で表示され、通知はされない）か、本人へのDM
     */
    static String destination(CustomMessage message, Localizer t)
    {
        return message.directMessage() ? t.text("custommessage.destination.dm") : "<#" + Long.toUnsignedString(message.channelId()) + ">";
    }
    
    /**
     * @return 改行をつめた、PREVIEW_LENGTH 文字までの抜粋
     */
    static String preview(MessageTemplate template)
    {
        String oneLine = template.text().replaceAll("\\s+", " ").trim().replace(BACKTICK, BACKTICK_LOOKALIKE);
        if(oneLine.codePointCount(0, oneLine.length()) <= PREVIEW_LENGTH)
            return oneLine;
        // 絵文字の途中で切らないよう、文字（コードポイント）の数で切る
        return oneLine.substring(0, oneLine.offsetByCodePoints(0, PREVIEW_LENGTH)) + "…";
    }
    
    /**
     * @return 文面をそのまま見せるコードブロック。最も長い文面でも、埋め込みの説明の上限に収まる
     */
    static String codeBlock(String text)
    {
        return CODE_FENCE + "\n" + CONSECUTIVE_BACKTICK.matcher(text).replaceAll(BACKTICK + ZERO_WIDTH_SPACE) + "\n" + CODE_FENCE;
    }
}
