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
import com.jagrosh.vortex.database.managers.GuildSelectionManager.GuildSelection;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.verification.VerificationService;
import java.util.List;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildMessageChannel;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandData;

/**
 * Webページでの認証の設定。認証に通った人に付けるロールを決め、認証ページへのボタンをチャンネルに置く。
 */
public class VerificationCommand extends AdminCommand
{
    private final static String ROLE_OPTION = "role";
    private final static String CHANNEL_OPTION = "channel";
    
    public VerificationCommand(Vortex vortex)
    {
        super(vortex);
    }

    @Override
    public SlashCommandData data()
    {
        return guildCommand("verification", "Configures verification on a web page").addSubcommands(
                new SubcommandData("status", "Shows whether verification is enabled"),
                new SubcommandData("add", "Enables verification and adds a role given to members who pass it")
                        .addOption(OptionType.ROLE, ROLE_OPTION, "Role to give to verified members", true),
                new SubcommandData("remove", "Removes a role given to verified members (disables verification if none are left)")
                        .addOption(OptionType.ROLE, ROLE_OPTION, "Role to stop giving", true),
                new SubcommandData("off", "Disables verification"),
                new SubcommandData("panel", "Posts a message with a button that opens the verification page")
                        .addOption(OptionType.CHANNEL, CHANNEL_OPTION, "Channel to post the message in (this channel if omitted)", false));
    }

    @Override
    public void execute(SlashCommandInteractionEvent event)
    {
        Localizer t = text(event);
        try
        {
            switch(event.getSubcommandName())
            {
                case "add" -> 
                {
                    Role role = event.getOption(ROLE_OPTION, OptionMapping::getAsRole);
                    event.reply(vortex.getGuildConfigService().addVerificationRole(event.getGuild(), role)
                            ? Replies.success(t.text("verification.roleAdded", role.getName()))
                            : Replies.warning(t.text("verification.roleAlreadyAdded", role.getName()))).queue();
                }
                case "remove" -> 
                {
                    Role role = event.getOption(ROLE_OPTION, OptionMapping::getAsRole);
                    if(!vortex.getGuildConfigService().removeFromSelection(event.getGuild(), GuildSelection.VERIFICATION_ROLES, role.getIdLong()))
                    {
                        event.reply(Replies.warning(t.text("verification.roleNotAdded", role.getName()))).queue();
                        return;
                    }
                    event.reply(Replies.success(t.text("verification.roleRemoved", role.getName()) + "\n" + describe(event, t))).queue();
                }
                case "off" -> 
                {
                    vortex.getGuildConfigService().disableVerification(event.getGuild());
                    event.reply(Replies.success(t.text("verification.off"))).queue();
                }
                case "panel" -> postPanel(event);
                default -> event.reply(Replies.success(describe(event, t))).queue();
            }
        }
        catch(InvalidSettingException invalid)
        {
            event.reply(Replies.error(invalid.describe(t))).queue();
        }
    }
    
    private String describe(SlashCommandInteractionEvent event, Localizer t)
    {
        List<Role> roles = vortex.getVerificationService().rolesOf(event.getGuild());
        return roles.isEmpty() ? t.text("verification.off") 
                : t.text("verification.status", roles.stream().map(role -> "`" + role.getName() + "`").collect(Collectors.joining(" ")), verificationUrl(event));
    }
    
    private void postPanel(SlashCommandInteractionEvent event)
    {
        Localizer t = text(event);
        if(vortex.getVerificationService().rolesOf(event.getGuild()).isEmpty())
            throw new InvalidSettingException("verificationNotEnabled");
        GuildChannel channel = event.getOption(CHANNEL_OPTION, event.getGuildChannel(), OptionMapping::getAsChannel);
        if(!(channel instanceof GuildMessageChannel target) || !target.canTalk())
            throw new InvalidSettingException("verificationPanelChannel");
        target.sendMessage(t.text("verification.panel", event.getGuild().getName(), VerificationService.RECORD_RETENTION.toDays()))
                .setComponents(ActionRow.of(Button.link(verificationUrl(event), t.text("verification.panelButton"))))
                .queue(sent -> event.reply(Replies.success(t.text("verification.panelPosted", target.getAsMention()))).setEphemeral(true).queue(), 
                        failure -> event.reply(Replies.error(t.text("verification.panelFailed"))).setEphemeral(true).queue());
    }
    
    private String verificationUrl(SlashCommandInteractionEvent event)
    {
        return vortex.getWebConfig().publicUrl() + "/verify/" + event.getGuild().getId();
    }
}
