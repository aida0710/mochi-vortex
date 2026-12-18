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

import static com.jagrosh.vortex.custommessage.CustomMessageEvent.*;

import java.util.List;

/**
 * 標準のログ（ログの形の文面で送るカスタムメッセージ）を、記録する内容ごとにまとめたもの。
 * 並びは、設定画面のチェックボックスと、コマンドの引数の並び。
 */
public enum StandardLogGroup
{
    MESSAGES("messages", MESSAGE_EDIT, MESSAGE_DELETE, MESSAGE_BULK_DELETE, LINK_REDIRECT),
    MEMBERS("members", MEMBER_JOIN, MEMBER_LEAVE, NAME_CHANGE, DISPLAY_NAME_CHANGE),
    VOICE("voice", VOICE_JOIN, VOICE_MOVE, VOICE_LEAVE),
    AVATAR("avatar", AVATAR_CHANGE);
    
    /** APIのキーと、コマンドの引数と、文言のキーに使う名前 */
    public final String key;
    public final List<CustomMessageEvent> events;
    
    StandardLogGroup(String key, CustomMessageEvent... events)
    {
        this.key = key;
        this.events = List.of(events);
    }
}
