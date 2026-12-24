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
package com.jagrosh.vortex.config;

import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;

/**
 * Botが通知を送る先として選ばれたチャンネルの検証。
 */
public class NotifyChannels
{
    /**
     * @param editor 設定を変えている人。この人に見えないチャンネルは断る
     */
    public static void requireUsable(Guild guild, Member editor, long channelId)
    {
        TextChannel channel = guild.getTextChannelById(channelId);
        if(channel == null || !editor.hasPermission(channel, Permission.VIEW_CHANNEL))
            throw new InvalidSettingException("entityMissing");
        if(!guild.getSelfMember().hasPermission(channel, GuildConfigService.LOG_CHANNEL_PERMISSIONS))
            throw new InvalidSettingException("logChannelPermissions", "#" + channel.getName());
    }
}
