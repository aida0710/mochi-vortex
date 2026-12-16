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

import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.commands.AdminCommand;
import com.jagrosh.vortex.commands.Replies;
import com.jagrosh.vortex.config.InvalidSettingException;
import com.jagrosh.vortex.database.Database;
import com.jagrosh.vortex.database.managers.AutomodManager;
import com.jagrosh.vortex.database.managers.GuildSelectionManager.GuildSelection;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.utils.FormatUtil;
import java.util.Set;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildMessageChannel;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandData;

/**
 * ハニーポット（投稿した人にストライクを付与する、おとりのチャンネル）の追加・削除・表示。
 */
public class HoneypotCommand extends AdminCommand
{
    private final static String CHANNEL_OPTION = "channel";
    private final static String STRIKES_OPTION = "strikes";
    
    public HoneypotCommand(Vortex vortex)
    {
        super(vortex);
    }

    @Override
    public SlashCommandData data()
    {
        return guildCommand("honeypot", "Sets trap channels; anyone who posts in them receives strikes").addSubcommands(
                new SubcommandData("add", "Adds a trap channel")
                        .addOption(OptionType.CHANNEL, CHANNEL_OPTION, "Channel to use as a trap", true)
                        .addOptions(new OptionData(OptionType.INTEGER, STRIKES_OPTION, 
                                "Strikes for posting in any of the trap channels (required for the first channel)", false)
                                .setRequiredRange(1, AutomodManager.MAX_STRIKES)),
                new SubcommandData("remove", "Removes a trap channel")
                        .addOption(OptionType.CHANNEL, CHANNEL_OPTION, "Channel to stop using as a trap", true),
                new SubcommandData("off", "Removes all trap channels"),
                new SubcommandData("status", "Shows the trap channels"));
    }

    @Override
    public void execute(SlashCommandInteractionEvent event)
    {
        Localizer t = text(event);
        Guild guild = event.getGuild();
        GuildChannel channel = event.getOption(CHANNEL_OPTION, OptionMapping::getAsChannel);
        try
        {
            event.reply(switch(event.getSubcommandName())
            {
                case "add" -> Replies.success(add(t, guild, channel, event.getOption(STRIKES_OPTION, OptionMapping::getAsInt)));
                case "remove" -> vortex.getGuildConfigService().removeFromSelection(guild, GuildSelection.HONEYPOT_CHANNELS, channel.getIdLong())
                        ? Replies.success(t.text("honeypot.removed", channel.getAsMention()))
                        : Replies.warning(t.text("honeypot.notAdded", channel.getAsMention()));
                case "off" -> 
                {
                    vortex.getDatabase().selections.replace(guild, GuildSelection.HONEYPOT_CHANNELS, Set.of());
                    yield Replies.success(t.text("honeypot.off"));
                }
                default -> Replies.success(describe(t, guild));
            }).queue();
        }
        catch(InvalidSettingException invalid)
        {
            event.reply(Replies.error(invalid.describe(t))).queue();
        }
    }
    
    /**
     * @param strikes 付与するストライク。全部のハニーポットに共通。nullなら今の値のまま
     */
    private String add(Localizer t, Guild guild, GuildChannel channel, Integer strikes)
    {
        Database database = vortex.getDatabase();
        if(!(channel instanceof GuildMessageChannel))
            throw new InvalidSettingException("honeypotNotMessageChannel");
        int newStrikes = strikes == null ? database.protection.getSettings(guild).honeypotStrikes() : strikes;
        if(newStrikes == 0)
            throw new InvalidSettingException("honeypotStrikesRequired");
        boolean wasOff = database.selections.getIds(guild, GuildSelection.HONEYPOT_CHANNELS).isEmpty();
        if(wasOff && !database.actions.hasPunishments(guild))
            throw new InvalidSettingException("automodNeedsPunishment");
        vortex.getGuildConfigService().addToSelection(guild, GuildSelection.HONEYPOT_CHANNELS, channel.getIdLong());
        database.protection.setHoneypotStrikes(guild, newStrikes);
        return t.text("honeypot.added", channel.getAsMention(), newStrikes);
    }
    
    private String describe(Localizer t, Guild guild)
    {
        Set<Long> channelIds = vortex.getDatabase().selections.getIds(guild, GuildSelection.HONEYPOT_CHANNELS);
        return channelIds.isEmpty() ? t.text("honeypot.off") 
                : t.text("honeypot.current", FormatUtil.mentionChannels(channelIds), vortex.getDatabase().protection.getSettings(guild).honeypotStrikes());
    }
}
