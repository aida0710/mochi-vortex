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
package com.jagrosh.vortex.level;

import com.jagrosh.vortex.custommessage.MessageTemplate;
import com.jagrosh.vortex.custommessage.TemplateVariable;
import com.jagrosh.vortex.i18n.Localizer;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * レベルが上がったときの通知。
 *
 * @param channelId 通知先のチャンネル。通知しないなら NO_CHANNEL
 * @param message   通知の文面。空なら、サーバーの言語の標準の文面を使う
 */
public record LevelUpNotification(long channelId, String message)
{
    public final static long NO_CHANNEL = 0;
    public final static String STANDARD_MESSAGE = "";
    public final static LevelUpNotification NONE = new LevelUpNotification(NO_CHANNEL, STANDARD_MESSAGE);
    /** 文面で使える変数 */
    public final static Set<TemplateVariable> VARIABLES = Collections.unmodifiableSet(EnumSet.of(TemplateVariable.MENTION, 
            TemplateVariable.DISPLAY_NAME, TemplateVariable.USER, TemplateVariable.USER_ID, TemplateVariable.LEVEL, TemplateVariable.EXP, 
            TemplateVariable.SERVER, TemplateVariable.MEMBER_COUNT, TemplateVariable.DATE, TemplateVariable.TIME));
    
    /**
     * @param message 入力された文面。空白だけなら、標準の文面を使う設定にする
     */
    public static LevelUpNotification ofInput(long channelId, String message, Localizer t)
    {
        boolean isStandard = message.isBlank() || message.equals(standardTemplate(t).text());
        return new LevelUpNotification(channelId, isStandard ? STANDARD_MESSAGE : message);
    }
    
    public static MessageTemplate standardTemplate(Localizer t)
    {
        return new MessageTemplate(t.text("level.standardMessage"));
    }
    
    public MessageTemplate template(Localizer t)
    {
        return message.equals(STANDARD_MESSAGE) ? standardTemplate(t) : new MessageTemplate(message);
    }
    
    public LevelUpNotification withChannel(long changedChannelId)
    {
        return new LevelUpNotification(changedChannelId, message);
    }
}
