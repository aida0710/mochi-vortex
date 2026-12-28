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
package com.jagrosh.vortex.commands.tools;

import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.channelexport.ChannelExport;
import com.jagrosh.vortex.channelexport.ChannelExportService;
import com.jagrosh.vortex.commands.AdminCommand;
import com.jagrosh.vortex.commands.Replies;
import com.jagrosh.vortex.config.InvalidSettingException;
import com.jagrosh.vortex.i18n.Localizer;
import java.util.List;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandData;

/**
 * チャンネルのメッセージと添付ファイルをZIPファイルにまとめる（エクスポート）。ダウンロードは、Webの設定画面から行う。
 */
public class ChannelExportCommand extends AdminCommand
{
    private final static String CHANNEL_OPTION = "channel";
    private final static String THREADS_OPTION = "threads";
    private final static String NUMBER_OPTION = "number";
    private final static ChannelType[] EXPORTABLE_TYPES = {ChannelType.TEXT, ChannelType.NEWS, ChannelType.VOICE, ChannelType.STAGE, 
            ChannelType.FORUM, ChannelType.MEDIA, ChannelType.GUILD_PUBLIC_THREAD, ChannelType.GUILD_PRIVATE_THREAD, ChannelType.GUILD_NEWS_THREAD};
    
    public ChannelExportCommand(Vortex vortex)
    {
        super(vortex);
    }

    @Override
    public SlashCommandData data()
    {
        return guildCommand("channelexport", "Saves the messages and attachments of a channel as a ZIP file").addSubcommands(
                new SubcommandData("create", "Starts exporting a channel; download the ZIP file on the web settings page when it is done")
                        .addOptions(new OptionData(OptionType.CHANNEL, CHANNEL_OPTION, "Channel, thread or forum to export (this channel if omitted)", false)
                                .setChannelTypes(EXPORTABLE_TYPES))
                        .addOption(OptionType.BOOLEAN, THREADS_OPTION, "Also export the threads of the channel (posts of a forum are always exported)", false),
                new SubcommandData("list", "Shows the exports of this server and where to download them"),
                new SubcommandData("delete", "Deletes an export, or cancels it if it has not finished")
                        .addOptions(new OptionData(OptionType.INTEGER, NUMBER_OPTION, "Number of the export in /channelexport list", true)
                                .setRequiredRange(1, ChannelExportService.MAX_EXPORTS_PER_GUILD + 1)));
    }

    @Override
    public void execute(SlashCommandInteractionEvent event)
    {
        switch(event.getSubcommandName())
        {
            case "create" -> create(event);
            case "list" -> list(event);
            default -> delete(event);
        }
    }
    
    // 応答は、どれも実行した本人にだけ見せる（非公開のチャンネルの名前を、ほかの人に見せないため）
    
    private void create(SlashCommandInteractionEvent event)
    {
        Localizer t = text(event);
        ChannelExportService exports = vortex.getChannelExportService();
        GuildChannel target = event.getOption(CHANNEL_OPTION, event.getGuildChannel(), OptionMapping::getAsChannel);
        try
        {
            exports.request(event.getMember(), target, event.getOption(THREADS_OPTION, false, OptionMapping::getAsBoolean));
        }
        catch(InvalidSettingException invalid)
        {
            event.reply(Replies.error(invalid.describe(t))).setEphemeral(true).queue();
            return;
        }
        event.reply(Replies.success(t.text("channelexport.started", target.getAsMention(), exports.pageUrl(event.getGuild()), 
                exports.config().retentionDays()))).setEphemeral(true).queue();
    }
    
    private void list(SlashCommandInteractionEvent event)
    {
        Localizer t = text(event);
        ChannelExportService exports = vortex.getChannelExportService();
        List<ChannelExport> visible = exports.visibleTo(event.getMember());
        if(visible.isEmpty())
        {
            event.reply(Replies.warning(t.text("channelexport.none"))).setEphemeral(true).queue();
            return;
        }
        StringBuilder lines = new StringBuilder(Replies.success(t.text("channelexport.listTitle", exports.pageUrl(event.getGuild()))));
        for(int i = 0; i < visible.size(); i++)
        {
            ChannelExport export = visible.get(i);
            lines.append("\n").append(t.text("channelexport.listLine", i + 1, "<#" + Long.toUnsignedString(export.channelId()) + ">", 
                    t.text("channelexport.status." + export.status().name()), "<t:" + export.createdEpochSeconds() + ":f>", export.messageCount()));
        }
        event.reply(lines.toString()).setEphemeral(true).queue();
    }
    
    private void delete(SlashCommandInteractionEvent event)
    {
        Localizer t = text(event);
        ChannelExportService exports = vortex.getChannelExportService();
        List<ChannelExport> visible = exports.visibleTo(event.getMember());
        int number = event.getOption(NUMBER_OPTION, OptionMapping::getAsInt);
        if(number > visible.size() || !exports.delete(event.getMember(), visible.get(number - 1).id()))
        {
            event.reply(Replies.error(t.text("channelexport.noSuchExport", number))).setEphemeral(true).queue();
            return;
        }
        event.reply(Replies.success(t.text("channelexport.deleted", number))).setEphemeral(true).queue();
    }
}
