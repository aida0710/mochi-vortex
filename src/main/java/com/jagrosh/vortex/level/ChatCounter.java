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
import com.jagrosh.vortex.database.managers.MemberExpManager;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message;

/**
 * チャット1件を1 EXPとして数え、レベルが上がったら知らせる。
 */
public class ChatCounter
{
    private final Vortex vortex;
    private final ChatCooldown cooldown = new ChatCooldown();
    private final LevelRewardGranter rewardGranter = new LevelRewardGranter();
    private final LevelUpNotifier notifier;
    
    public ChatCounter(Vortex vortex)
    {
        this.vortex = vortex;
        this.notifier = new LevelUpNotifier(vortex, new CustomMessageSender(vortex));
    }
    
    /**
     * @param message メンバーが送ったメッセージ。Botのメッセージと、AutoModが削除したメッセージは渡さないこと
     */
    public void onMessage(Message message)
    {
        Guild guild = message.getGuild();
        LevelSettings settings = vortex.getLevelSettingsService().settings(guild);
        Member member = message.getMember();
        // 「参加しました」などのDiscordが送るお知らせも、本人のメッセージとして届く
        if(!settings.enabled() || member == null || message.getType().isSystem() || settings.excludes(message.getGuildChannel()))
            return;
        if(!cooldown.startUnlessRunning(member, message.getTimeCreated(), settings.cooldownSeconds()))
            return;
        long exp = vortex.getDatabase().memberExp.addOne(guild.getIdLong(), member.getIdLong());
        if(exp == MemberExpManager.NOT_SAVED)
            return;
        int level = settings.formula().levelOf(exp);
        rewardGranter.grantMissing(member, level, settings.rewards());
        if(level > settings.formula().levelOf(exp - 1))
            notifier.notify(member, new MemberLevel(level, exp), settings.notification());
    }
}
