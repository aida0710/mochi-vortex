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

import com.jagrosh.vortex.utils.LogUtil;
import com.jagrosh.vortex.Constants;
import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.commands.AdminCommand;
import com.jagrosh.vortex.commands.Replies;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.config.AutomodConfig;
import com.jagrosh.vortex.config.GuildConfigService;
import com.jagrosh.vortex.config.GuildConfigService.LogType;
import com.jagrosh.vortex.config.InvalidSettingException;
import java.util.ArrayList;
import java.util.List;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.attribute.IPermissionContainer;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandData;

/**
 * まとめて行う初期設定。推奨設定の適用、ミュートロールの作成、外部アプリの制限。
 */
public class SetupCommand extends AdminCommand
{
    private final static String MUTED_ROLE_NAME = "Muted";
    // ミュートロールで拒否する権限。発言（スレッド内を含む）・リアクション・スレッドの作成・ボイスへの参加と発言
    private final static Permission[] MUTED_DENIED_PERMISSIONS = {Permission.MESSAGE_SEND, Permission.MESSAGE_SEND_IN_THREADS, 
            Permission.MESSAGE_ADD_REACTION, Permission.CREATE_PUBLIC_THREADS, Permission.CREATE_PRIVATE_THREADS, 
            Permission.VOICE_CONNECT, Permission.VOICE_SPEAK};
    
    private final static String RECOMMENDED_SUBCOMMAND = "recommended";
    private final static String AUTOMOD_SUBCOMMAND = "automod";
    private final static String EXTERNAL_APPS_SUBCOMMAND = "externalapps";
    
    public SetupCommand(Vortex vortex)
    {
        super(vortex);
    }

    @Override
    public SlashCommandData data()
    {
        return guildCommand("setup", "Sets up a feature with recommended settings").addSubcommands(
            new SubcommandData(RECOMMENDED_SUBCOMMAND, "Enables the recommended punishments and automod settings; settings already made are kept"),
            new SubcommandData(AUTOMOD_SUBCOMMAND, "Enables the recommended automod settings; settings already made are kept"),
            new SubcommandData("muterole", "Creates the 'Muted' role (or updates the existing one) and denies it in every channel"),
            new SubcommandData(EXTERNAL_APPS_SUBCOMMAND, "Removes the Use External Apps permission from @everyone to stop spam through user-installed apps")
        );
    }

    @Override
    public void execute(SlashCommandInteractionEvent event)
    {
        Localizer t = text(event);
        if(event.getSubcommandName().equals(RECOMMENDED_SUBCOMMAND) || event.getSubcommandName().equals(AUTOMOD_SUBCOMMAND))
        {
            applyRecommended(event, event.getSubcommandName().equals(RECOMMENDED_SUBCOMMAND));
            return;
        }
        if(event.getSubcommandName().equals(EXTERNAL_APPS_SUBCOMMAND))
        {
            removeExternalAppsFromEveryone(event);
            return;
        }
        if(!ensureBotPermissions(event, Permission.MANAGE_ROLES, Permission.MANAGE_PERMISSIONS))
            return;
        Role existing = vortex.getDatabase().settings.getSettings(event.getGuild()).getMutedRole(event.getGuild());
        if(existing != null && !event.getGuild().getSelfMember().canInteract(existing))
        {
            event.reply(Replies.error(t.text("setup.existingRoleAboveBot", existing.getName()))).queue();
            return;
        }
        if(existing != null && !event.getMember().canInteract(existing))
        {
            event.reply(Replies.error(t.text("setup.existingRoleAboveYou", existing.getName()))).queue();
            return;
        }
        // 全チャンネルの権限を書き換えるので時間がかかる。応答を保留して別スレッドで進める
        event.deferReply().queue();
        runDeferred(event, () -> event.getHook().sendMessage(setUpMutedRole(t, event.getGuild(), existing)).queue());
    }
    
    /**
     * 利用者が自分のアカウントに入れたアプリ（外部アプリ）のコマンドを、このサーバーで全員に見える形では使えなくする。
     * 権限を外すと、外部アプリの応答は実行した本人にだけ見えるようになるので、スパムに使えなくなる。
     */
    private void removeExternalAppsFromEveryone(SlashCommandInteractionEvent event)
    {
        Localizer t = text(event);
        // Discordは、Bot自身が持っていない権限を、Botにロールから外させない
        if(!ensureBotPermissions(event, Permission.MANAGE_ROLES, Permission.USE_EXTERNAL_APPLICATIONS))
            return;
        Role everyone = event.getGuild().getPublicRole();
        if(!everyone.hasPermission(Permission.USE_EXTERNAL_APPLICATIONS))
        {
            event.reply(Replies.success(t.text("setup.externalAppsAlreadyOff"))).queue();
            return;
        }
        everyone.getManager().revokePermissions(Permission.USE_EXTERNAL_APPLICATIONS)
                .reason(LogUtil.auditReasonFormat(event.getMember(), "Setup: external apps")).queue(
                done -> event.reply(Replies.success(t.text("setup.externalAppsOff"))).queue(), 
                failure -> event.reply(Replies.error(t.text("setup.externalAppsFailed"))).queue());
    }
    
    /**
     * @param withPunishments 処罰も推奨設定で埋めるならtrue。falseならAutoModだけを設定する
     */
    private void applyRecommended(SlashCommandInteractionEvent event, boolean withPunishments)
    {
        Localizer t = text(event);
        Guild guild = event.getGuild();
        GuildConfigService config = vortex.getGuildConfigService();
        boolean hadPunishments = vortex.getDatabase().actions.hasPunishments(guild);
        if(!withPunishments && !hadPunishments)
        {
            event.reply(Replies.error(t.text("setup.needsPunishment"))).queue();
            return;
        }
        AutomodConfig before = config.automod(guild);
        try
        {
            if(withPunishments)
                config.applyRecommended(guild);
            else
                config.applyRecommendedAutomod(guild);
        }
        catch(InvalidSettingException invalid)
        {
            event.reply(Replies.error(invalid.describe(t))).queue();
            return;
        }
        List<String> enabled = enabledRules(t, before, config.automod(guild));
        if(enabled.isEmpty() && hadPunishments)
        {
            event.reply(Replies.success(t.text("setup.nothingToChange"))).queue();
            return;
        }
        StringBuilder message = new StringBuilder(t.text(withPunishments ? "setup.recommendedComplete" : "setup.automodComplete"));
        enabled.forEach(line -> message.append("\n").append(Constants.SUCCESS).append(" ").append(line));
        message.append("\n").append(Constants.WARNING).append(" ").append(t.text("setup.automodSkipped"));
        if(withPunishments && config.logChannel(guild, LogType.MOD) == null)
            message.append("\n").append(Constants.WARNING).append(" ").append(t.text("setup.noModLog"));
        event.reply(message.toString())
                .setEmbeds(new EmbedBuilder().setColor(guild.getSelfMember().getColor())
                        .addField(vortex.getDatabase().actions.getAllPunishmentsDisplay(guild, t))
                        .build())
                .queue();
    }
    
    /**
     * @return before では無効で、after で有効になったルールの説明
     */
    private static List<String> enabledRules(Localizer t, AutomodConfig before, AutomodConfig after)
    {
        List<String> enabled = new ArrayList<>();
        if(before.inviteStrikes() != after.inviteStrikes())
            enabled.add(t.text("setup.invites", after.inviteStrikes()));
        if(before.referralStrikes() != after.referralStrikes())
            enabled.add(t.text("setup.referrals", after.referralStrikes()));
        if(before.duplicateStrikes() != after.duplicateStrikes())
            enabled.add(t.text("setup.duplicates", after.duplicateDeleteThreshold(), after.duplicateStrikes(), after.duplicateStrikeThreshold()));
        if(before.copypastaStrikes() != after.copypastaStrikes())
            enabled.add(t.text("setup.copypastas", after.copypastaStrikes()));
        if(before.maxMentions() != after.maxMentions())
            enabled.add(t.text("setup.maxMentions", after.maxMentions()));
        if(before.maxRoleMentions() != after.maxRoleMentions())
            enabled.add(t.text("setup.maxRoleMentions", after.maxRoleMentions()));
        if(before.maxLines() != after.maxLines())
            enabled.add(t.text("setup.maxLines", after.maxLines()));
        if(before.raidJoins() != after.raidJoins())
            enabled.add(t.text("setup.autoRaid", after.raidJoins(), after.raidSeconds()));
        if(!before.dehoistCharacter().equals(after.dehoistCharacter()))
            enabled.add(t.text("setup.dehoist", after.dehoistCharacter()));
        return enabled;
    }
    
    /**
     * @param existing 既にあるミュートロール。無ければnull（新しく作る）
     */
    private String setUpMutedRole(Localizer t, Guild guild, Role existing)
    {
        try
        {
            Role mutedRole = existing != null ? existing 
                    : guild.createRole().setName(MUTED_ROLE_NAME).setPermissions(Permission.EMPTY_PERMISSIONS).complete();
            int updated = 0;
            // スレッドとフォーラムの投稿は権限の設定を持たず、親チャンネルの設定に従う
            for(GuildChannel channel: guild.getChannels())
            {
                if(channel instanceof IPermissionContainer container)
                {
                    container.upsertPermissionOverride(mutedRole).deny(MUTED_DENIED_PERMISSIONS).complete();
                    updated++;
                }
            }
            vortex.getDatabase().settings.setMutedRole(guild, mutedRole);
            return Replies.success(t.text("setup.mutedRoleDone", mutedRole.getName(), updated));
        }
        catch(RuntimeException failure)
        {
            return Replies.error(t.text("setup.mutedRoleFailed"));
        }
    }
}
