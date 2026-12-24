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
package com.jagrosh.vortex.web;

import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.level.LevelFormula;
import com.jagrosh.vortex.level.LevelReward;
import com.jagrosh.vortex.level.LevelSettings;
import com.jagrosh.vortex.level.LevelUpNotification;
import java.util.List;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;

/**
 * レベルの設定を、Webの設定画面と受け渡す形へ変換する。
 */
public class LevelApi
{
    private final Vortex vortex;
    
    public LevelApi(Vortex vortex)
    {
        this.vortex = vortex;
    }
    
    public record LevelRewardConfig(int level, String roleId) {}
    
    /**
     * @param notifyChannelId 知らせないならnull
     * @param message         通知の文面。空にして保存すると、標準の文面に戻る
     */
    public record LevelsConfig(boolean enabled, int cooldownSeconds, int squareCoefficient, int linearCoefficient, 
            String notifyChannelId, String message, List<LevelRewardConfig> rewards, boolean removesPreviousRewards, List<String> excludedChannelIds) {}
    
    /**
     * @return 通知の文面で使える変数の名前
     */
    public static List<String> messageVariables()
    {
        return LevelUpNotification.VARIABLES.stream().map(variable -> variable.name).collect(Collectors.toList());
    }
    
    public LevelsConfig read(Guild guild)
    {
        LevelSettings settings = vortex.getLevelSettingsService().settings(guild);
        LevelUpNotification notification = settings.notification();
        return new LevelsConfig(settings.enabled(), settings.cooldownSeconds(), 
                settings.formula().squareCoefficient(), settings.formula().linearCoefficient(), 
                EntityIds.format(notification.channelId(), LevelUpNotification.NO_CHANNEL), notification.template(vortex.localizer(guild)).text(), 
                settings.rewards().stream().map(reward -> new LevelRewardConfig(reward.level(), Long.toUnsignedString(reward.roleId()))).collect(Collectors.toList()), 
                settings.removesPreviousRewards(), 
                settings.excludedChannelIds().stream().map(Long::toUnsignedString).collect(Collectors.toList()));
    }
    
    public void write(Guild guild, Member editor, LevelsConfig config)
    {
        long notifyChannelId = EntityIds.parse(config.notifyChannelId(), LevelUpNotification.NO_CHANNEL);
        vortex.getLevelSettingsService().replaceSettings(guild, editor, new LevelSettings(config.enabled(), config.cooldownSeconds(), 
                new LevelFormula(config.squareCoefficient(), config.linearCoefficient()), 
                LevelUpNotification.ofInput(notifyChannelId, config.message(), vortex.localizer(guild)), 
                config.rewards().stream().map(reward -> new LevelReward(reward.level(), EntityIds.require(reward.roleId()))).collect(Collectors.toList()), 
                config.removesPreviousRewards(), 
                config.excludedChannelIds().stream().map(EntityIds::require).collect(Collectors.toList())));
    }
}
