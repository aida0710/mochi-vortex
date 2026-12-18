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

import com.jagrosh.vortex.config.InvalidSettingException;
import com.jagrosh.vortex.custommessage.CustomMessage;
import com.jagrosh.vortex.custommessage.CustomMessageEvent;
import com.jagrosh.vortex.custommessage.CustomMessageService;
import com.jagrosh.vortex.custommessage.MessageTemplate;
import com.jagrosh.vortex.custommessage.StandardLogGroup;
import com.jagrosh.vortex.i18n.Localizer;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;

/**
 * カスタムメッセージの設定を、Webの設定画面と受け渡す形へ変換する。
 */
public class CustomMessageApi
{
    private final CustomMessageService service;
    
    public CustomMessageApi(CustomMessageService service)
    {
        this.service = service;
    }
    
    /**
     * @param event         イベントの名前（CustomMessageEvent の key）
     * @param channelId     送信先のチャンネルのID。選ばれていない、削除されている、またはDMで送るならnull
     * @param directMessage 本人へのDMで送るならtrue
     */
    public record CustomMessageConfig(String event, String channelId, boolean directMessage, String template) {}
    
    /**
     * @param pauseJoinsInRaid レイドモード中に、参加のメッセージを送らないならtrue
     */
    public record CustomMessagesConfig(List<CustomMessageConfig> messages, boolean pauseJoinsInRaid) {}
    
    /**
     * 設定画面でイベントを選ぶときの選択肢。
     *
     * @param variables       文面で使える変数の名前（波かっこは付けない）
     * @param initialTemplate 登録を追加したときに入れておく文面（Botの言語）
     */
    public record EventOption(String event, List<String> variables, String initialTemplate) {}
    
    /**
     * 設定画面の「標準のログ」で選ぶ、記録する内容。
     *
     * @param group  StandardLogGroup の key
     * @param events まとめて追加するイベント（CustomMessageEvent の key）
     */
    public record StandardLogGroupOption(String group, List<String> events) {}
    
    public CustomMessagesConfig read(Guild guild)
    {
        List<CustomMessageConfig> messages = service.messages(guild).stream()
                .map(message -> new CustomMessageConfig(message.event().key, 
                        guild.getTextChannelById(message.channelId()) == null ? null : Long.toUnsignedString(message.channelId()), 
                        message.directMessage(), message.template().text()))
                .collect(Collectors.toList());
        return new CustomMessagesConfig(messages, service.pausesJoinMessagesInRaid(guild));
    }
    
    public static List<EventOption> eventOptions(Localizer t)
    {
        return Arrays.stream(CustomMessageEvent.values())
                .map(event -> new EventOption(event.key, 
                        event.variables.stream().map(variable -> variable.name).collect(Collectors.toList()), 
                        event.initialTemplate(t).text()))
                .collect(Collectors.toList());
    }
    
    public static List<StandardLogGroupOption> standardLogGroups()
    {
        return Arrays.stream(StandardLogGroup.values())
                .map(group -> new StandardLogGroupOption(group.key, group.events.stream().map(event -> event.key).collect(Collectors.toList())))
                .collect(Collectors.toList());
    }
    
    public void write(Guild guild, Member editor, CustomMessagesConfig config)
    {
        // 検証に通らなければ、ここで断られて何も保存されない
        service.replaceMessages(guild, editor, config.messages().stream().map(CustomMessageApi::parse).collect(Collectors.toList()));
        service.setPausesJoinMessagesInRaid(guild, config.pauseJoinsInRaid());
    }
    
    private static CustomMessage parse(CustomMessageConfig message)
    {
        CustomMessageEvent event = CustomMessageEvent.ofKey(message.event());
        if(event == null)
            throw new InvalidSettingException("unknownCustomMessageEvent", message.event());
        return new CustomMessage(event, message.directMessage() ? CustomMessage.NO_CHANNEL : channelId(message.channelId()), message.directMessage(), 
                new MessageTemplate(message.template() == null ? "" : message.template()));
    }
    
    /**
     * @return 数値にしたID。選ばれていない、または形がおかしければ NO_CHANNEL（保存時の検証で断られる）
     */
    private static long channelId(String channelId)
    {
        if(channelId == null)
            return CustomMessage.NO_CHANNEL;
        try
        {
            return Long.parseUnsignedLong(channelId);
        }
        catch(NumberFormatException notAnId)
        {
            return CustomMessage.NO_CHANNEL;
        }
    }
}
