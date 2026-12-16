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

import com.jagrosh.vortex.config.GuildConfigService;
import com.jagrosh.vortex.config.InvalidSettingException;
import com.jagrosh.vortex.database.managers.CustomMessageManager;
import com.jagrosh.vortex.database.managers.GuildToggleManager;
import com.jagrosh.vortex.database.managers.GuildToggleManager.GuildToggle;
import java.util.ArrayList;
import java.util.List;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;

/**
 * カスタムメッセージの設定の検証と保存。検証に通らない値は {@link InvalidSettingException} で断り、何も保存しない。
 */
public class CustomMessageService
{
    /** 1つのサーバーに登録できる数 */
    public final static int MAX_MESSAGES = 30;
    
    private final CustomMessageManager manager;
    private final GuildToggleManager toggles;
    
    public CustomMessageService(CustomMessageManager manager, GuildToggleManager toggles)
    {
        this.manager = manager;
        this.toggles = toggles;
    }
    
    /**
     * @return レイドモード中に、参加のメッセージを送らない設定ならtrue
     */
    public boolean pausesJoinMessagesInRaid(Guild guild)
    {
        return toggles.isEnabled(guild, GuildToggle.PAUSE_JOIN_MESSAGES_IN_RAID);
    }
    
    public void setPausesJoinMessagesInRaid(Guild guild, boolean pauses)
    {
        toggles.setEnabled(guild, GuildToggle.PAUSE_JOIN_MESSAGES_IN_RAID, pauses);
    }
    
    public List<CustomMessage> messages(Guild guild)
    {
        return manager.getMessages(guild);
    }
    
    /**
     * 登録の一覧を、渡された内容で置き換える。
     *
     * @param editor 設定を変えている人。この人がDiscordでできないメンションは、Botにもさせない
     */
    public void replaceMessages(Guild guild, Member editor, List<CustomMessage> messages)
    {
        if(messages.size() > MAX_MESSAGES)
            throw new InvalidSettingException("tooManyCustomMessages", MAX_MESSAGES);
        // 変えていない登録は、検査をやり直さない（権限が足りなくなったチャンネルがあると、ほかの登録まで保存できなくなる）。
        // 同じ内容を増やした分は検査するよう、既存の1件につき1回だけ対応させる
        List<CustomMessage> unchanged = new ArrayList<>(manager.getMessages(guild));
        for(int i = 0; i < messages.size(); i++)
            if(!unchanged.remove(messages.get(i)))
                validate(guild, editor, messages.get(i), i + 1);
        manager.replaceMessages(guild, messages);
    }
    
    /**
     * @param number 何件目の登録か（エラーの文に使う）
     */
    private static void validate(Guild guild, Member editor, CustomMessage message, int number)
    {
        MessageTemplate template = message.template();
        if(template.text().isBlank())
            throw new InvalidSettingException("customMessageEmpty", number);
        if(template.text().length() > MessageTemplate.MAX_LENGTH)
            throw new InvalidSettingException("customMessageTooLong", number, MessageTemplate.MAX_LENGTH);
        List<String> unusable = template.unusableVariables(message.event());
        if(!unusable.isEmpty())
            throw new InvalidSettingException("customMessageVariable", number, String.join(" ", unusable));
        
        if(message.directMessage())
        {
            // 退出した人などにはBotからDMを送れないので、参加だけで使える
            if(message.event() != CustomMessageEvent.MEMBER_JOIN)
                throw new InvalidSettingException("customMessageDirect", number);
            return;
        }
        TextChannel channel = guild.getTextChannelById(message.channelId());
        if(channel == null || !editor.hasPermission(channel, Permission.VIEW_CHANNEL))
            throw new InvalidSettingException("customMessageChannel", number);
        if(!guild.getSelfMember().hasPermission(channel, GuildConfigService.LOG_CHANNEL_PERMISSIONS))
            throw new InvalidSettingException("logChannelPermissions", "#" + channel.getName());
        if(mentionsRestricted(guild, template) && !editor.hasPermission(channel, Permission.MESSAGE_MENTION_EVERYONE))
            throw new InvalidSettingException("customMessageMention", number);
    }
    
    /**
     * @return 「@everyone、@here、すべてのロールにメンション」の権限が無い人には通知できないメンションを含むならtrue
     */
    private static boolean mentionsRestricted(Guild guild, MessageTemplate template)
    {
        return template.mentionsEveryone() || template.mentionedRoleIds().stream()
                .map(guild::getRoleById)
                .anyMatch(role -> role != null && !role.isMentionable());
    }
}
