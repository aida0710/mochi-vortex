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

import com.jagrosh.vortex.config.GrantedRoles;
import com.jagrosh.vortex.config.InvalidSettingException;
import com.jagrosh.vortex.config.NotifyChannels;
import com.jagrosh.vortex.custommessage.MessageTemplate;
import com.jagrosh.vortex.database.managers.LevelSettingsManager;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;

/**
 * レベルの設定の検証と保存。検証に通らない値は {@link InvalidSettingException} で断り、何も保存しない。
 */
public class LevelSettingsService
{
    private final LevelSettingsManager manager;
    
    public LevelSettingsService(LevelSettingsManager manager)
    {
        this.manager = manager;
    }
    
    /**
     * @return 保存したあとにDiscordで削除された、ロールとチャンネルを除いた設定
     */
    public LevelSettings settings(Guild guild)
    {
        LevelSettings saved = manager.getSettings(guild);
        boolean hasNotifyChannel = guild.getTextChannelById(saved.notification().channelId()) != null;
        return saved
                .withNotification(hasNotifyChannel ? saved.notification() : saved.notification().withChannel(LevelUpNotification.NO_CHANNEL))
                .withRewards(saved.rewards().stream().filter(reward -> guild.getRoleById(reward.roleId()) != null).collect(Collectors.toList()))
                .withExcludedChannels(saved.excludedChannelIds().stream().filter(channelId -> guild.getGuildChannelById(channelId) != null)
                        .collect(Collectors.toList()));
    }
    
    /**
     * @param editor 設定を変えている人。この人に見えないチャンネルは、新しく選べない
     */
    public void replaceSettings(Guild guild, Member editor, LevelSettings settings)
    {
        LevelSettings current = settings(guild);
        validateCounting(settings);
        validateMessage(settings.notification());
        // 変えていないチャンネルとロールは、検査をやり直さない（Botの権限が足りなくなったものがあると、ほかの設定まで保存できなくなる）
        long channelId = settings.notification().channelId();
        if(channelId != LevelUpNotification.NO_CHANNEL && channelId != current.notification().channelId())
            NotifyChannels.requireUsable(guild, editor, channelId);
        validateRewards(guild, settings.rewards(), current.rewards());
        validateExcludedChannels(guild, editor, settings.excludedChannelIds(), current.excludedChannelIds());
        manager.setSettings(guild, settings.withRewards(settings.rewards().stream()
                .sorted(Comparator.comparingInt(LevelReward::level)).collect(Collectors.toList())));
    }
    
    private static void validateCounting(LevelSettings settings)
    {
        if(settings.cooldownSeconds() < 0 || settings.cooldownSeconds() > LevelSettings.MAX_COOLDOWN_SECONDS)
            throw new InvalidSettingException("levelCooldown", LevelSettings.MAX_COOLDOWN_SECONDS);
        if(!settings.formula().isUsable())
            throw new InvalidSettingException("levelFormula", LevelFormula.MAX_COEFFICIENT);
    }
    
    private static void validateMessage(LevelUpNotification notification)
    {
        if(notification.message().length() > MessageTemplate.MAX_LENGTH)
            throw new InvalidSettingException("levelMessageTooLong", MessageTemplate.MAX_LENGTH);
        List<String> unusable = new MessageTemplate(notification.message()).unusableVariables(LevelUpNotification.VARIABLES);
        if(!unusable.isEmpty())
            throw new InvalidSettingException("levelMessageVariable", String.join(" ", unusable));
    }
    
    private static void validateRewards(Guild guild, List<LevelReward> rewards, List<LevelReward> current)
    {
        if(rewards.size() > LevelSettings.MAX_REWARDS)
            throw new InvalidSettingException("levelTooManyRewards", LevelSettings.MAX_REWARDS);
        if(rewards.stream().anyMatch(reward -> reward.level() < 1 || reward.level() > LevelReward.MAX_LEVEL))
            throw new InvalidSettingException("levelRewardLevel", LevelReward.MAX_LEVEL);
        if(rewards.stream().map(LevelReward::roleId).distinct().count() < rewards.size())
            throw new InvalidSettingException("levelRewardDuplicate");
        for(LevelReward reward: rewards)
        {
            Role role = guild.getRoleById(reward.roleId());
            if(role == null)
                throw new InvalidSettingException("entityMissing");
            if(current.stream().noneMatch(existing -> existing.roleId() == reward.roleId()))
                GrantedRoles.requireGrantable(guild, role);
        }
    }
    
    private static void validateExcludedChannels(Guild guild, Member editor, List<Long> channelIds, List<Long> current)
    {
        if(channelIds.size() > LevelSettings.MAX_EXCLUDED_CHANNELS)
            throw new InvalidSettingException("tooManySelected", LevelSettings.MAX_EXCLUDED_CHANNELS);
        for(long channelId: channelIds)
        {
            GuildChannel channel = guild.getGuildChannelById(channelId);
            boolean isAdded = !current.contains(channelId);
            if(channel == null || isAdded && !editor.hasPermission(channel, Permission.VIEW_CHANNEL))
                throw new InvalidSettingException("entityMissing");
        }
    }
}
