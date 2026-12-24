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

import java.util.EnumMap;
import com.jagrosh.vortex.config.SpamRuleSetting;
import com.jagrosh.vortex.automod.NewMemberRestriction;
import com.jagrosh.vortex.automod.SpamRule;
import com.jagrosh.vortex.Action;
import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.config.AutomodConfig;
import com.jagrosh.vortex.config.GrantedRoles;
import com.jagrosh.vortex.config.GuildConfigService;
import com.jagrosh.vortex.config.GuildConfigService.FilterDefinition;
import com.jagrosh.vortex.config.GuildConfigService.Punishment;
import com.jagrosh.vortex.config.InvalidSettingException;
import com.jagrosh.vortex.config.RecommendedSettings;
import com.jagrosh.vortex.i18n.Language;
import com.jagrosh.vortex.web.CustomMessageApi.CustomMessagesConfig;
import com.jagrosh.vortex.web.CustomMessageApi.EventOption;
import com.jagrosh.vortex.web.CustomMessageApi.StandardLogGroupOption;
import com.jagrosh.vortex.web.ForumSupportApi.ForumOption;
import com.jagrosh.vortex.web.ForumSupportApi.ForumSupportConfig;
import com.jagrosh.vortex.web.LevelApi.LevelsConfig;
import com.jagrosh.vortex.database.managers.GuildSelectionManager.GuildSelection;
import com.jagrosh.vortex.database.managers.GuildSettingsDataManager.GuildSettings;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;

/**
 * Webの設定画面に返す・画面から受け取る設定の形と、その組み立て。
 * IDは文字列で受け渡す（JavaScriptの数値では64ビットの値を正確に持てないため）。
 */
public class GuildConfigApi
{
    private final Vortex vortex;
    private final GuildConfigService config;
    private final CustomMessageApi customMessages;
    private final ForumSupportApi forumSupports;
    private final LevelApi levels;
    
    public GuildConfigApi(Vortex vortex)
    {
        this.vortex = vortex;
        this.config = vortex.getGuildConfigService();
        this.customMessages = new CustomMessageApi(vortex.getCustomMessageService());
        this.forumSupports = new ForumSupportApi(vortex.getForumSupportService());
        this.levels = new LevelApi(vortex);
    }
    
    /**
     * @return 検証と保存を行う処理層。形の変換が要らない設定は、ここへ直接渡す
     */
    public GuildConfigService config()
    {
        return config;
    }
    
    public CustomMessageApi customMessages()
    {
        return customMessages;
    }
    
    public ForumSupportApi forumSupports()
    {
        return forumSupports;
    }
    
    public LevelApi levels()
    {
        return levels;
    }
    
    public record GuildSummary(String id, String name, String iconUrl, int memberCount) {}
    
    /**
     * @param type          TEXT、VOICE、FORUM、CATEGORY など
     * @param canHoldLog    モデレーションログやカスタムメッセージの送信先に選べるならtrue（テキストチャンネルで、Botに必要な権限がある）
     */
    public record ChannelOption(String id, String name, String type, boolean canHoldLog) {}
    
    /**
     * @param color     #rrggbb の形。色が無ければnull
     * @param grantable レベルが上がった人などに、Botが自動で付与するロールとして選べるならtrue
     */
    public record RoleOption(String id, String name, String color, boolean grantable) {}
    
    /**
     * @param timezone        Asia/Tokyo のようなタイムゾーンのID
     * @param botLanguage     Botがこのサーバーで返す文の言語のコード（設定画面の表示の言語とは別）。nullなら変えない
     * @param modLogChannelId モデレーションログの出力先のチャンネルID。出していなければnull
     */
    public record GeneralConfig(List<String> moderatorRoleIds, String mutedRoleId, String timezone, String botLanguage, String modLogChannelId) {}
    
    /**
     * @param action MUTE、KICK、SOFTBAN、SILENTBAN、BAN
     */
    public record PunishmentConfig(int strikes, String action, int minutes) {}
    
    /**
     * 推奨設定を適用したあとの設定。画面は、いまの設定との違いを「適用すると変わるもの」として見せる。
     */
    public record RecommendedConfig(List<PunishmentConfig> punishments, AutomodConfig automod) {}
    
    public record IgnoreConfig(List<String> roleIds, List<String> channelIds) {}
    
    /**
     * @param mutedRoleFallbackName ミュートロールが未設定のときに代わりに使う「Muted」という名前のロールの名前。無ければnull（タイムアウトを使う）
     * @param canResolveLinks リンクのリダイレクト先を調べる機能を、このBotで使えるならtrue
     * @param raidMode        いまレイドモード中ならtrue
     * @param spamRules       追加の検査の名前（SpamRule の key）から、その設定への対応。全部の検査が入る
     * @param customMessageEvents カスタムメッセージに選べるイベント
     * @param standardLogGroups   「標準のログ」で選べる、記録する内容
     * @param forums              対応を管理できるフォーラムと、そのタグ
     * @param forumSupports       forums と同じ並びの、フォーラムごとの対応管理の設定
     * @param levelMessageVariables レベルアップの通知の文面で使える変数の名前
     * @param newMemberRestrictions 新規メンバーの制限の名前（NewMemberRestriction の key）から、禁止する時間（分）への対応。全部の制限が入り、無効なら0
     */
    public record GuildConfig(GuildSummary guild, List<ChannelOption> channels, List<RoleOption> roles,
            GeneralConfig general, AutomodConfig automod, List<PunishmentConfig> punishments, List<FilterDefinition> filters,
            IgnoreConfig ignores, List<String> inviteWhitelist, String mutedRoleFallbackName, boolean canResolveLinks, boolean raidMode,
            Map<String,SpamRuleSetting> spamRules, CustomMessagesConfig customMessages, List<EventOption> customMessageEvents, List<StandardLogGroupOption> standardLogGroups,
            Map<String,Integer> newMemberRestrictions, List<ForumOption> forums, List<ForumSupportConfig> forumSupports, 
            LevelsConfig levels, List<String> levelMessageVariables, RecommendedConfig recommended) {}
    
    /**
     * @return その利用者が設定を変更できるサーバー（Botが入っていて、利用者が「サーバー管理」の権限を持つ）
     */
    public List<GuildSummary> manageableGuilds(long userId)
    {
        return vortex.getShardManager().getGuildCache().stream()
                .filter(guild -> canManage(guild, userId))
                .map(GuildConfigApi::summarize)
                .collect(Collectors.toList());
    }
    
    /**
     * @return 利用者が設定を変更できるサーバー。Botが入っていない、または権限が無ければnull
     */
    public Guild manageableGuild(String guildId, long userId)
    {
        Guild guild;
        try
        {
            guild = vortex.getShardManager().getGuildById(guildId);
        }
        catch(NumberFormatException notAnId)
        {
            return null;
        }
        return guild != null && canManage(guild, userId) ? guild : null;
    }
    
    private static boolean canManage(Guild guild, long userId)
    {
        Member member = guild.getMemberById(userId);
        return member != null && member.hasPermission(Permission.MANAGE_SERVER);
    }
    
    /**
     * @param viewer 設定を見ている利用者。チャンネルの一覧は、この人が見られるチャンネルに絞る
     *               （「サーバー管理」の権限だけでは、非公開チャンネルは見えない）
     */
    public GuildConfig read(Guild guild, Member viewer)
    {
        GuildSettings settings = vortex.getDatabase().settings.getSettings(guild);
        TextChannel modLogChannel = config.modLogChannel(guild);
        List<String> moderatorRoleIds = vortex.getDatabase().selections.getRoles(guild, GuildSelection.MODERATOR_ROLES).stream()
                .map(Role::getId).collect(Collectors.toList());
        Role mutedRole = settings.getConfiguredMutedRole(guild);
        Role mutedRoleInUse = settings.getMutedRole(guild);
        GeneralConfig general = new GeneralConfig(moderatorRoleIds, 
                mutedRole == null ? null : mutedRole.getId(), settings.getTimezone().getId(), config.language(guild).code, 
                modLogChannel == null ? null : modLogChannel.getId());
        
        List<ChannelOption> channels = guild.getChannels().stream()
                .filter(channel -> viewer.hasPermission(channel, Permission.VIEW_CHANNEL))
                .map(channel -> new ChannelOption(channel.getId(), channel.getName(), channel.getType().name(), 
                        channel instanceof TextChannel text && guild.getSelfMember().hasPermission(text, GuildConfigService.LOG_CHANNEL_PERMISSIONS)))
                .collect(Collectors.toList());
        List<RoleOption> roles = guild.getRoles().stream()
                .filter(role -> !role.isPublicRole())
                .map(role -> new RoleOption(role.getId(), role.getName(), 
                        role.getColors().getPrimary() == null ? null : String.format("#%06x", role.getColors().getPrimaryRaw() & 0xFFFFFF), 
                        GrantedRoles.isGrantable(guild, role)))
                .collect(Collectors.toList());
        List<Punishment> punishments = config.punishments(guild);
        AutomodConfig automod = config.automod(guild);
        RecommendedConfig recommended = new RecommendedConfig(toConfig(RecommendedSettings.fillInPunishments(punishments)), 
                RecommendedSettings.fillInAutomod(automod));
        IgnoreConfig ignores = new IgnoreConfig(
                config.ignoredRoles(guild).stream().map(Role::getId).collect(Collectors.toList()),
                config.ignoredChannels(guild).stream().map(GuildChannel::getId).collect(Collectors.toList()));
        Map<String,SpamRuleSetting> spamRules = new LinkedHashMap<>();
        config.spamRules(guild).forEach((rule, setting) -> spamRules.put(rule.key, setting));
        Map<NewMemberRestriction,Integer> enabledRestrictions = config.newMemberRestrictions(guild);
        Map<String,Integer> newMemberRestrictions = new LinkedHashMap<>();
        for(NewMemberRestriction restriction: NewMemberRestriction.values())
            newMemberRestrictions.put(restriction.key, enabledRestrictions.getOrDefault(restriction, 0));
        return new GuildConfig(summarize(guild), channels, roles, general, automod, toConfig(punishments), config.filters(guild), ignores,
                config.inviteWhitelist(guild).stream().map(String::valueOf).collect(Collectors.toList()),
                mutedRole == null && mutedRoleInUse != null ? mutedRoleInUse.getName() : null,
                vortex.getAutoMod().canResolveLinks(), settings.isInRaidMode(), spamRules,
                customMessages.read(guild), CustomMessageApi.eventOptions(vortex.localizer(guild)), CustomMessageApi.standardLogGroups(), 
                newMemberRestrictions, ForumSupportApi.forums(guild, viewer), forumSupports.read(guild, viewer), 
                levels.read(guild), LevelApi.messageVariables(), recommended);
    }
    
    private static List<PunishmentConfig> toConfig(List<Punishment> punishments)
    {
        return punishments.stream()
                .map(punishment -> new PunishmentConfig(punishment.strikes(), punishment.action().name(), punishment.minutes()))
                .collect(Collectors.toList());
    }
    
    public void writeGeneral(Guild guild, GeneralConfig general)
    {
        // 先に全部の値を確かめてから保存する（途中まで保存して失敗、を避ける）
        List<Role> moderatorRoles = roles(guild, general.moderatorRoleIds());
        Role mutedRole = roleOrNull(guild, general.mutedRoleId());
        String modLogChannelId = general.modLogChannelId();
        TextChannel modLogChannel = modLogChannelId == null || modLogChannelId.isEmpty() ? null : guild.getTextChannelById(modLogChannelId);
        if(modLogChannelId != null && !modLogChannelId.isEmpty() && modLogChannel == null)
            throw new InvalidSettingException("entityMissing");
        
        Language botLanguage = general.botLanguage() == null ? null : Language.ofCode(general.botLanguage());
        if(general.botLanguage() != null && botLanguage == null)
            throw new InvalidSettingException("unknownLanguage", general.botLanguage());
        
        config.replaceModeratorRoles(guild, moderatorRoles);
        config.setTimezone(guild, general.timezone());
        if(botLanguage != null)
            config.setLanguage(guild, botLanguage);
        config.setMutedRole(guild, mutedRole);
        // 変えていない出力先は、権限の検査をやり直さない（権限が足りなくなったチャンネルがあると、ほかの設定まで保存できなくなる）
        if(!Objects.equals(config.modLogChannel(guild), modLogChannel))
            config.setModLogChannel(guild, modLogChannel);
    }
    
    /**
     * @param rule 追加の検査の名前（SpamRule の key）
     */
    public record SpamRuleConfig(String rule, int limit, int strikes) {}
    
    /**
     * @param settings 変える検査の設定。入っていない検査は変えない
     */
    public void writeSpamRules(Guild guild, List<SpamRuleConfig> settings)
    {
        Map<SpamRule,SpamRuleSetting> parsed = new EnumMap<>(SpamRule.class);
        for(SpamRuleConfig setting: settings)
        {
            SpamRule rule = SpamRule.ofKey(setting.rule());
            if(rule == null)
                throw new InvalidSettingException("unknownSpamRule", setting.rule());
            parsed.put(rule, new SpamRuleSetting(setting.limit(), setting.strikes()));
        }
        config.setSpamRules(guild, parsed);
    }
    
    /**
     * @param minutes 制限の名前（NewMemberRestriction の key）から、禁止する時間（分）への対応
     */
    public void writeNewMemberRestrictions(Guild guild, Map<String,Integer> minutes)
    {
        Map<NewMemberRestriction,Integer> parsed = new EnumMap<>(NewMemberRestriction.class);
        minutes.forEach((key, value) -> 
        {
            NewMemberRestriction restriction = NewMemberRestriction.ofKey(key);
            if(restriction == null || value == null)
                throw new InvalidSettingException("unknownNewMemberRestriction", key);
            parsed.put(restriction, value);
        });
        config.replaceNewMemberRestrictions(guild, parsed);
    }
    
    public void writePunishments(Guild guild, List<PunishmentConfig> punishments)
    {
        List<Punishment> parsed = new ArrayList<>();
        for(PunishmentConfig punishment: punishments)
            parsed.add(new Punishment(punishment.strikes(), actionOf(punishment.action()), punishment.minutes()));
        config.replacePunishments(guild, parsed);
    }
    
    public void writeIgnores(Guild guild, IgnoreConfig ignores)
    {
        List<Role> roles = roles(guild, ignores.roleIds());
        List<GuildChannel> channels = new ArrayList<>();
        for(String channelId: ignores.channelIds() == null ? List.<String>of() : ignores.channelIds())
            channels.add(requireFound(guild.getGuildChannelById(channelId)));
        config.replaceIgnores(guild, roles, channels);
    }
    
    public void writeInviteWhitelist(Guild guild, List<String> guildIds)
    {
        List<Long> parsed = new ArrayList<>();
        for(String guildId: guildIds)
        {
            try
            {
                parsed.add(Long.parseUnsignedLong(guildId.trim()));
            }
            catch(NumberFormatException notAnId)
            {
                throw new InvalidSettingException("invalidServerId", guildId);
            }
        }
        config.replaceInviteWhitelist(guild, parsed);
    }
    
    private static GuildSummary summarize(Guild guild)
    {
        return new GuildSummary(guild.getId(), guild.getName(), guild.getIconUrl(), guild.getMemberCount());
    }
    
    private static Role roleOrNull(Guild guild, String roleId)
    {
        if(roleId == null || roleId.isEmpty())
            return null;
        return requireFound(guild.getRoleById(roleId));
    }
    
    /**
     * @param roleIds nullなら、1つも選ばれていないものとして扱う
     */
    private static List<Role> roles(Guild guild, List<String> roleIds)
    {
        List<Role> roles = new ArrayList<>();
        for(String roleId: roleIds == null ? List.<String>of() : roleIds)
            roles.add(requireFound(guild.getRoleById(roleId)));
        return roles;
    }
    
    private static <T> T requireFound(T entity)
    {
        if(entity == null)
            throw new InvalidSettingException("entityMissing");
        return entity;
    }
    
    private static Action actionOf(String name)
    {
        try
        {
            return Action.valueOf(name);
        }
        catch(IllegalArgumentException | NullPointerException unknown)
        {
            throw new InvalidSettingException("invalidAction", name);
        }
    }
}
