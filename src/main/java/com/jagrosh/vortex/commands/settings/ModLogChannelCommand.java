/*
 * Copyright 2016-2021 John Grosh (jagrosh).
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

import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.commands.AdminCommand;
import com.jagrosh.vortex.commands.Replies;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.config.GuildConfigService;
import com.jagrosh.vortex.config.InvalidSettingException;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;

/**
 * モデレーションログの出力先のチャンネルを表示・設定する。
 */
public class ModLogChannelCommand extends AdminCommand
{
    private final static String CHANNEL_OPTION = "channel";
    private final static String OFF_OPTION = "off";
    public ModLogChannelCommand(Vortex vortex)
    {
        super(vortex);
    }

    @Override
    public SlashCommandData data()
    {
        return guildCommand("modlog", "Views or sets the channel the moderation log is sent to")
                .addOptions(new OptionData(OptionType.CHANNEL, CHANNEL_OPTION, "Channel to send the moderation log to (shows the current channel if omitted)", false)
                        .setChannelTypes(ChannelType.TEXT))
                .addOption(OptionType.BOOLEAN, OFF_OPTION, "Stop sending the moderation log", false);
    }

    @Override
    public void execute(SlashCommandInteractionEvent event)
    {
        Localizer t = text(event);
        Guild guild = event.getGuild();
        TextChannel channel = event.getOption(CHANNEL_OPTION, option -> option.getAsChannel().asTextChannel());
        boolean off = event.getOption(OFF_OPTION, false, OptionMapping::getAsBoolean);
        if(!off && channel == null)
        {
            event.reply(currentState(t, guild)).queue();
            return;
        }
        try
        {
            vortex.getGuildConfigService().setModLogChannel(guild, off ? null : channel);
            event.reply(Replies.success(off ? t.text("modlogchannel.off") : t.text("modlogchannel.set", channel.getAsMention()))).queue();
        }
        catch(InvalidSettingException invalid)
        {
            event.reply(Replies.error(invalid.describe(t))).queue();
        }
    }
    
    private String currentState(Localizer t, Guild guild)
    {
        TextChannel current = vortex.getGuildConfigService().modLogChannel(guild);
        if(current == null)
            return Replies.warning(t.text("modlogchannel.notEnabled"));
        String state = Replies.success(t.text("modlogchannel.current", current.getAsMention()));
        if(!guild.getSelfMember().hasPermission(current, GuildConfigService.LOG_CHANNEL_PERMISSIONS))
            state += "\n" + Replies.warning(t.text("modlogchannel.missingPermissions", current.getAsMention()));
        return state;
    }
}
