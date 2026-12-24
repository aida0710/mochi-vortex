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
package com.jagrosh.vortex.commands.settings;

import java.util.Map;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.unions.GuildChannelUnion;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.requests.restaction.interactions.ReplyCallbackAction;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * サブコマンドを実行したイベントの代役。
 */
final class SubcommandStandIn
{
    /**
     * @param options 引数の名前から値への対応。ロールとチャンネルは、ID（Long）で渡す
     */
    static SlashCommandInteractionEvent event(Guild guild, Member member, String subcommand, Map<String,Object> options)
    {
        // 値の取り出し方を渡す getOption は、JDAの実装をそのまま使う
        SlashCommandInteractionEvent event = mock(SlashCommandInteractionEvent.class, call -> 
                call.getMethod().getName().equals("getOption") && call.getArguments().length > 1 ? call.callRealMethod() : RETURNS_DEFAULTS.answer(call));
        ReplyCallbackAction reply = mock(ReplyCallbackAction.class, RETURNS_SELF);
        when(event.reply(anyString())).thenReturn(reply);
        when(event.getSubcommandName()).thenReturn(subcommand);
        when(event.getGuild()).thenReturn(guild);
        when(event.getMember()).thenReturn(member);
        options.forEach((name, value) -> 
        {
            OptionMapping option = option(value);
            when(event.getOption(name)).thenReturn(option);
        });
        return event;
    }
    
    private static OptionMapping option(Object value)
    {
        OptionMapping option = mock(OptionMapping.class);
        if(value instanceof Long id)
        {
            Role role = mock(Role.class);
            GuildChannelUnion channel = mock(GuildChannelUnion.class);
            when(role.getIdLong()).thenReturn(id);
            when(channel.getIdLong()).thenReturn(id);
            when(option.getAsRole()).thenReturn(role);
            when(option.getAsChannel()).thenReturn(channel);
        }
        else if(value instanceof Integer number)
            when(option.getAsInt()).thenReturn(number);
        else if(value instanceof Boolean flag)
            when(option.getAsBoolean()).thenReturn(flag);
        else
            when(option.getAsString()).thenReturn((String) value);
        return option;
    }
}
