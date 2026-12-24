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
import com.jagrosh.vortex.i18n.Localizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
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
     * @param number 何件目の登録か（1から。設定画面の「メッセージ N」と同じ並び）
     */
    public CustomMessage message(Guild guild, int number)
    {
        List<CustomMessage> messages = messages(guild);
        requireNumber(number, messages.size());
        return messages.get(number - 1);
    }
    
    /**
     * 1件を最後に追加する。
     */
    public void addMessage(Guild guild, Member editor, CustomMessage message)
    {
        List<CustomMessage> messages = new ArrayList<>(messages(guild));
        messages.add(message);
        replaceMessages(guild, editor, messages);
    }
    
    /**
     * number 件目の登録を置き換える。
     *
     * @param expected 置き換える前の登録。そのあいだに一覧が変わり、number 件目が別の登録になっていたら、何も変えずに断る
     */
    public void replaceMessage(Guild guild, Member editor, int number, CustomMessage expected, CustomMessage replacement)
    {
        List<CustomMessage> messages = new ArrayList<>(messages(guild));
        if(number < 1 || number > messages.size() || !messages.get(number - 1).equals(expected))
            throw new InvalidSettingException("customMessageChanged", number);
        messages.set(number - 1, replacement);
        replaceMessages(guild, editor, messages);
    }
    
    /**
     * @return 削除した登録
     */
    public CustomMessage removeMessage(Guild guild, int number)
    {
        List<CustomMessage> messages = new ArrayList<>(messages(guild));
        requireNumber(number, messages.size());
        CustomMessage removed = messages.remove(number - 1);
        // 残る登録は変わらないので、検証しない
        manager.replaceMessages(guild, messages);
        return removed;
    }
    
    /**
     * 文面のほかを、保存するときと同じに確かめる。文面を入力してもらう前に、送れない送信先や上限を断るため。
     *
     * @param number 何件目の登録になるか
     */
    public void checkExceptTemplate(Guild guild, Member editor, CustomMessage message, int number)
    {
        if(number > MAX_MESSAGES)
            throw new InvalidSettingException("tooManyCustomMessages", MAX_MESSAGES);
        requireDestination(guild, editor, message, number);
    }
    
    /**
     * 選んだ内容の標準のログのうち、その送信先にまだ登録されていないものを、各イベントの最初の文面で追加する。
     *
     * @param t サーバーのBotの言語。最初の文面に使う
     * @return 追加した登録。すべて登録済みなら空
     */
    public List<CustomMessage> addStandardLogs(Guild guild, Member editor, long channelId, Set<StandardLogGroup> groups, Localizer t)
    {
        List<CustomMessage> messages = new ArrayList<>(messages(guild));
        List<CustomMessage> added = new ArrayList<>();
        // 選んだ順ではなく、StandardLogGroup の並びの順に追加する
        for(StandardLogGroup group: StandardLogGroup.values())
        {
            if(!groups.contains(group))
                continue;
            for(CustomMessageEvent event: group.events)
                if(messages.stream().noneMatch(message -> message.event() == event && message.channelId() == channelId && !message.directMessage()))
                    added.add(new CustomMessage(event, channelId, false, event.initialTemplate(t)));
        }
        if(added.isEmpty())
            return added;
        messages.addAll(added);
        replaceMessages(guild, editor, messages);
        return added;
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
        List<String> unusable = template.unusableVariables(message.event().variables);
        if(!unusable.isEmpty())
            throw new InvalidSettingException("customMessageVariable", number, String.join(" ", unusable));
        TextChannel channel = requireDestination(guild, editor, message, number);
        if(channel != null && mentionsRestricted(guild, template) && !editor.hasPermission(channel, Permission.MESSAGE_MENTION_EVERYONE))
            throw new InvalidSettingException("customMessageMention", number);
    }
    
    /**
     * 送信先に送れるかを確かめる。
     *
     * @return 送信先のチャンネル。本人へのDMならnull
     */
    private static TextChannel requireDestination(Guild guild, Member editor, CustomMessage message, int number)
    {
        if(message.directMessage())
        {
            // 退出した人などにはBotからDMを送れないので、参加だけで使える
            if(message.event() != CustomMessageEvent.MEMBER_JOIN)
                throw new InvalidSettingException("customMessageDirect", number);
            return null;
        }
        TextChannel channel = guild.getTextChannelById(message.channelId());
        if(channel == null || !editor.hasPermission(channel, Permission.VIEW_CHANNEL))
            throw new InvalidSettingException("customMessageChannel", number);
        if(!guild.getSelfMember().hasPermission(channel, GuildConfigService.LOG_CHANNEL_PERMISSIONS))
            throw new InvalidSettingException("logChannelPermissions", "#" + channel.getName());
        return channel;
    }
    
    private static void requireNumber(int number, int count)
    {
        if(number < 1 || number > count)
            throw new InvalidSettingException("customMessageNumber", number, count);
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
