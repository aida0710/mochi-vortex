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
import com.jagrosh.vortex.config.GuildConfigService;
import com.jagrosh.vortex.config.InvalidSettingException;
import com.jagrosh.vortex.database.managers.GuildSelectionManager.GuildSelection;
import com.jagrosh.vortex.i18n.Localizer;
import java.util.List;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandData;

/**
 * すべてのモデレーションのコマンドを使えるロールの追加・削除・一覧。
 */
public class ModeratorRoleCommand extends AdminCommand
{
    private final static String ROLE_OPTION = "role";
    
    public ModeratorRoleCommand(Vortex vortex)
    {
        super(vortex);
    }

    @Override
    public SlashCommandData data()
    {
        return guildCommand("modrole", "Sets the roles that can use all moderation commands").addSubcommands(
                new SubcommandData("add", "Adds a moderator role").addOption(OptionType.ROLE, ROLE_OPTION, "Role to add", true),
                new SubcommandData("remove", "Removes a moderator role").addOption(OptionType.ROLE, ROLE_OPTION, "Role to remove", true),
                new SubcommandData("list", "Shows the moderator roles"));
    }

    @Override
    public void execute(SlashCommandInteractionEvent event)
    {
        Localizer t = text(event);
        Guild guild = event.getGuild();
        GuildConfigService config = vortex.getGuildConfigService();
        Role role = event.getOption(ROLE_OPTION, OptionMapping::getAsRole);
        try
        {
            event.reply(switch(event.getSubcommandName())
            {
                case "add" -> config.addToSelection(guild, GuildSelection.MODERATOR_ROLES, role.getIdLong())
                        ? Replies.success(t.text("modrole.added", role.getName()))
                        : Replies.warning(t.text("modrole.alreadyAdded", role.getName()));
                case "remove" -> config.removeFromSelection(guild, GuildSelection.MODERATOR_ROLES, role.getIdLong())
                        ? Replies.success(t.text("modrole.removed", role.getName()))
                        : Replies.warning(t.text("modrole.notAdded", role.getName()));
                default -> Replies.success(describe(t, vortex.getDatabase().selections.getRoles(guild, GuildSelection.MODERATOR_ROLES)));
            }).queue();
        }
        catch(InvalidSettingException invalid)
        {
            event.reply(Replies.error(invalid.describe(t))).queue();
        }
    }
    
    private static String describe(Localizer t, List<Role> roles)
    {
        return roles.isEmpty() ? t.text("modrole.none")
                : t.text("modrole.list", roles.stream().map(role -> "`" + role.getName() + "`").collect(Collectors.joining(" ")));
    }
}
