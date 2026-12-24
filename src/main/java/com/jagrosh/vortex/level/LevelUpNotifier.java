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

import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.custommessage.CustomMessageSender;
import com.jagrosh.vortex.custommessage.TemplateValues;
import com.jagrosh.vortex.custommessage.TemplateVariable;
import java.util.Set;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.exceptions.PermissionException;

/**
 * レベルが上がったことを、設定されたチャンネルに知らせる。
 */
class LevelUpNotifier
{
    private final Vortex vortex;
    private final CustomMessageSender customMessageSender;
    
    /**
     * @param customMessageSender 文面の変数の値を組み立てるのに使う
     */
    LevelUpNotifier(Vortex vortex, CustomMessageSender customMessageSender)
    {
        this.vortex = vortex;
        this.customMessageSender = customMessageSender;
    }
    
    void notify(Member member, MemberLevel reached, LevelUpNotification notification)
    {
        Guild guild = member.getGuild();
        TextChannel channel = guild.getTextChannelById(notification.channelId());
        if(channel == null)
            return;
        TemplateValues values = customMessageSender.userValues(guild, member.getUser())
                .put(TemplateVariable.LEVEL, reached.level())
                .put(TemplateVariable.EXP, reached.exp());
        try
        {
            // 誰でもチャットするだけで送れるメッセージなので、文面に @everyone やロールのメンションがあっても、通知は本人だけに届ける
            channel.sendMessage(notification.template(vortex.localizer(guild)).render(values))
                    .setAllowedMentions(Set.of())
                    .mentionUsers(member.getIdLong())
                    .queue(sent -> {}, failure -> {});
        }
        catch(PermissionException ignore) {} // 保存した後に、通知先の権限が外された
    }
}
