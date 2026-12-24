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

import net.dv8tion.jda.api.components.buttons.ButtonStyle;

/**
 * ステータスのボタンに選べる色。
 */
public enum ForumButtonStyle
{
    PRIMARY("primary", ButtonStyle.PRIMARY),
    SUCCESS("success", ButtonStyle.SUCCESS),
    SECONDARY("secondary", ButtonStyle.SECONDARY),
    DANGER("danger", ButtonStyle.DANGER);
    
    /** Webの設定画面・コマンドの選択肢・書き出しで使う名前 */
    public final String key;
    public final ButtonStyle buttonStyle;
    
    ForumButtonStyle(String key, ButtonStyle buttonStyle)
    {
        this.key = key;
        this.buttonStyle = buttonStyle;
    }
    
    /**
     * @return データベースに保存する番号。Discordの番号をそのまま使う
     */
    public int id()
    {
        return buttonStyle.getKey();
    }
    
    /**
     * @return 知らない番号ならSECONDARY
     */
    public static ForumButtonStyle ofId(int id)
    {
        for(ForumButtonStyle style: values())
            if(style.id() == id)
                return style;
        return SECONDARY;
    }
    
    /**
     * @return 知らない名前ならnull
     */
    public static ForumButtonStyle ofKey(String key)
    {
        for(ForumButtonStyle style: values())
            if(style.key.equals(key))
                return style;
        return null;
    }
}
