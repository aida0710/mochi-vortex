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
import com.jagrosh.vortex.forum.ForumButtonStyle;
import com.jagrosh.vortex.forum.ForumFlow;
import com.jagrosh.vortex.forum.ForumNotifications;
import com.jagrosh.vortex.forum.ForumStatus;
import com.jagrosh.vortex.forum.ForumSupport;
import com.jagrosh.vortex.forum.ForumSupportService;
import com.jagrosh.vortex.i18n.Localizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.ForumChannel;
import net.dv8tion.jda.api.entities.channel.forums.ForumTag;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandData;

/**
 * フォーラムの対応管理の設定。設定画面の「フォーラム管理」と同じことができる。
 */
public class ForumCommand extends AdminCommand
{
    private final static String SHOW = "show";
    private final static String FORUM_OPTION = "forum";
    private final static String TAG_OPTION = "tag";
    private final static String STYLE_OPTION = "color";
    private final static String REASON_OPTION = "reason";
    private final static String NOTIFIES_OPTION = "notify";
    private final static String CLOSES_OPTION = "close";
    private final static String ROLE_OPTION = "role";
    private final static String CHANNEL_OPTION = "channel";
    private final static String HOUR_OPTION = "hour";
    private final static String OPENED_OPTION = "opened";
    private final static String REPLIED_OPTION = "replied";
    private final static String RESOLVED_OPTION = "resolved";
    private final static String INACTIVE_DAYS_OPTION = "inactivedays";
    private final static String REOPEN_OPTION = "reopen";
    /** タグの名前の代わりに指定すると、その場面ではステータスを変えない設定になる */
    private final static String NO_TAG = "none";
    
    public ForumCommand(Vortex vortex)
    {
        super(vortex);
    }

    @Override
    public SlashCommandData data()
    {
        OptionData style = new OptionData(OptionType.STRING, STYLE_OPTION, "Color of the button (gray if omitted for a new status)", false);
        style.addChoice("Blue", ForumButtonStyle.PRIMARY.key);
        style.addChoice("Green", ForumButtonStyle.SUCCESS.key);
        style.addChoice("Gray", ForumButtonStyle.SECONDARY.key);
        style.addChoice("Red", ForumButtonStyle.DANGER.key);
        return guildCommand("forum", "Shows and changes how the posts of a forum are handled").addSubcommands(
                new SubcommandData(SHOW, "Shows the settings of a forum")
                        .addOptions(forumOption()),
                new SubcommandData("on", "Starts handling the posts of a forum (only posts made from now on)")
                        .addOptions(forumOption()),
                new SubcommandData("off", "Stops handling the posts of a forum")
                        .addOptions(forumOption()),
                new SubcommandData("status", "Adds a tag as a status, or changes its button")
                        .addOptions(forumOption(), tagOption(TAG_OPTION, "Name of the tag", true), style, 
                                new OptionData(OptionType.BOOLEAN, REASON_OPTION, "Ask for a reason when the button is pressed", false),
                                new OptionData(OptionType.BOOLEAN, NOTIFIES_OPTION, "Notify when a post gets this status", false),
                                new OptionData(OptionType.BOOLEAN, CLOSES_OPTION, "Close a post when it gets this status", false)),
                new SubcommandData("removestatus", "Stops using a tag as a status")
                        .addOptions(forumOption(), tagOption(TAG_OPTION, "Name of the tag", true)),
                new SubcommandData("addrole", "Adds a role that handles the posts")
                        .addOptions(forumOption(), new OptionData(OptionType.ROLE, ROLE_OPTION, "Role that can press the status buttons", true)),
                new SubcommandData("removerole", "Removes a role that handles the posts")
                        .addOptions(forumOption(), new OptionData(OptionType.ROLE, ROLE_OPTION, "Role to remove", true)),
                new SubcommandData("notify", "Sets the channel for notifications")
                        .addOptions(forumOption(), new OptionData(OptionType.CHANNEL, CHANNEL_OPTION, "Channel (omit to stop notifications)", false)
                                .setChannelTypes(ChannelType.TEXT)),
                new SubcommandData("digest", "Sends the list of posts waiting for a staff reply every day")
                        .addOptions(forumOption(), new OptionData(OptionType.INTEGER, HOUR_OPTION, "Hour in the timezone of the server (omit to stop)", false)
                                .setRequiredRange(0, ForumNotifications.MAX_HOUR)),
                new SubcommandData("flow", "Sets when the status changes automatically (omitted items are not changed)")
                        .addOptions(forumOption(), 
                                tagOption(OPENED_OPTION, "Status when a post is made (\"none\" to leave it unchanged)", false),
                                tagOption(REPLIED_OPTION, "Status when staff reply (\"none\" to leave it unchanged)", false),
                                tagOption(RESOLVED_OPTION, "Status when the post is resolved (\"none\" to remove the Resolved button)", false),
                                new OptionData(OptionType.INTEGER, INACTIVE_DAYS_OPTION, "Days without messages before a post is resolved (0 to turn off)", false)
                                        .setRequiredRange(0, ForumFlow.MAX_INACTIVE_DAYS),
                                new OptionData(OptionType.BOOLEAN, REOPEN_OPTION, "Go back to the replied status when the poster writes after it was resolved", false)))
                .addSubcommands(ForumQuestionSubcommands.data());
    }
    
    static OptionData forumOption()
    {
        return new OptionData(OptionType.CHANNEL, FORUM_OPTION, "Forum", true).setChannelTypes(ChannelType.FORUM);
    }
    
    static OptionData tagOption(String name, String description, boolean isRequired)
    {
        return new OptionData(OptionType.STRING, name, description, isRequired).setMaxLength(ForumTag.MAX_NAME_LENGTH);
    }

    @Override
    public void execute(SlashCommandInteractionEvent event)
    {
        Localizer t = text(event);
        ForumChannel forum = event.getOption(FORUM_OPTION, option -> option.getAsChannel().asForumChannel());
        ForumSupportService service = vortex.getForumSupportService();
        ForumSupport current = service.support(forum);
        if(event.getSubcommandName().equals(SHOW))
        {
            reply(event, t.text("forum.command.settings", forum.getAsMention()), new ForumSupportListing(forum, t).embed(current));
            return;
        }
        try
        {
            ForumSupport changed = change(event, forum, current);
            service.replaceSupports(event.getGuild(), event.getMember(), List.of(changed));
            reply(event, Replies.success(t.text("forum.command.saved", forum.getAsMention())), new ForumSupportListing(forum, t).embed(changed));
        }
        catch(InvalidSettingException invalid)
        {
            event.reply(Replies.error(invalid.describe(t))).setAllowedMentions(Set.of()).queue();
        }
    }
    
    /**
     * 設定に入っているロールへ通知が届かないようにして返す。
     */
    private static void reply(SlashCommandInteractionEvent event, String message, MessageEmbed settings)
    {
        event.reply(message).setEmbeds(settings).setAllowedMentions(Set.of()).queue();
    }
    
    private static ForumSupport change(SlashCommandInteractionEvent event, ForumChannel forum, ForumSupport current)
    {
        return switch(event.getSubcommandName())
        {
            case "on" -> current.withEnabled(true);
            case "off" -> current.withEnabled(false);
            case "status" -> current.withStatuses(withStatus(event, forum, current));
            case "removestatus" -> withoutStatus(current, requireTag(forum, event.getOption(TAG_OPTION, OptionMapping::getAsString)));
            case "addrole" -> current.withStaffRoles(withRole(current, event.getOption(ROLE_OPTION, option -> option.getAsRole().getIdLong())));
            case "removerole" -> current.withStaffRoles(withoutRole(current, event.getOption(ROLE_OPTION, option -> option.getAsRole().getIdLong())));
            case "notify" -> current.withNotifications(current.notifications().withChannel(
                    event.getOption(CHANNEL_OPTION, ForumNotifications.NO_CHANNEL, option -> option.getAsChannel().getIdLong())));
            case "digest" -> current.withNotifications(current.notifications().withDigestHour(
                    event.getOption(HOUR_OPTION, ForumNotifications.NO_DIGEST, OptionMapping::getAsInt)));
            case "flow" -> current.withFlow(changedFlow(event, forum, current.flow()));
            case ForumQuestionSubcommands.QUESTION, ForumQuestionSubcommands.REMOVE_QUESTION, ForumQuestionSubcommands.CHOICE_TAG, ForumQuestionSubcommands.TITLE -> 
                    current.withQuestionnaire(ForumQuestionSubcommands.change(event, forum, current.questionnaire()));
            default -> throw new IllegalArgumentException("Unknown subcommand: " + event.getSubcommandName());
        };
    }
    
    /**
     * @return タグを追加した一覧。既に使っているタグなら、指定された項目だけを変える
     */
    private static List<ForumStatus> withStatus(SlashCommandInteractionEvent event, ForumChannel forum, ForumSupport current)
    {
        long tagId = requireTag(forum, event.getOption(TAG_OPTION, OptionMapping::getAsString));
        ForumStatus existing = current.status(tagId);
        ForumStatus base = existing == null ? new ForumStatus(tagId, ForumButtonStyle.SECONDARY, false, false, false) : existing;
        ForumStatus changed = new ForumStatus(tagId, 
                event.getOption(STYLE_OPTION, base.buttonStyle(), option -> ForumButtonStyle.ofKey(option.getAsString())), 
                event.getOption(REASON_OPTION, base.requiresReason(), OptionMapping::getAsBoolean), 
                event.getOption(NOTIFIES_OPTION, base.notifies(), OptionMapping::getAsBoolean), 
                event.getOption(CLOSES_OPTION, base.closes(), OptionMapping::getAsBoolean));
        List<ForumStatus> statuses = new ArrayList<>(current.statuses());
        if(existing == null)
            statuses.add(changed);
        else
            statuses.replaceAll(status -> status.tagId() == tagId ? changed : status);
        return statuses;
    }
    
    /**
     * 自動で変える流れで使っていたら、そこからも外す（外さないと、保存のときの検証で断られる）。
     */
    private static ForumSupport withoutStatus(ForumSupport current, long tagId)
    {
        ForumFlow flow = current.flow();
        ForumFlow changedFlow = new ForumFlow(withoutTag(flow.openedTagId(), tagId), withoutTag(flow.staffRepliedTagId(), tagId), 
                withoutTag(flow.resolvedTagId(), tagId), flow.inactiveDays(), flow.reopens());
        return current.withFlow(changedFlow)
                .withStatuses(current.statuses().stream().filter(status -> status.tagId() != tagId).collect(Collectors.toList()));
    }
    
    private static long withoutTag(long tagId, long removedTagId)
    {
        return tagId == removedTagId ? ForumSupport.NO_STATUS : tagId;
    }
    
    private static List<Long> withRole(ForumSupport current, long roleId)
    {
        List<Long> roleIds = new ArrayList<>(current.staffRoleIds());
        if(!roleIds.contains(roleId))
            roleIds.add(roleId);
        return roleIds;
    }
    
    private static List<Long> withoutRole(ForumSupport current, long roleId)
    {
        return current.staffRoleIds().stream().filter(id -> id != roleId).collect(Collectors.toList());
    }
    
    private static ForumFlow changedFlow(SlashCommandInteractionEvent event, ForumChannel forum, ForumFlow current)
    {
        return new ForumFlow(
                flowTag(event.getOption(OPENED_OPTION), forum, current.openedTagId()), 
                flowTag(event.getOption(REPLIED_OPTION), forum, current.staffRepliedTagId()), 
                flowTag(event.getOption(RESOLVED_OPTION), forum, current.resolvedTagId()), 
                event.getOption(INACTIVE_DAYS_OPTION, current.inactiveDays(), OptionMapping::getAsInt), 
                event.getOption(REOPEN_OPTION, current.reopens(), OptionMapping::getAsBoolean));
    }
    
    /**
     * @param option 省略されていればnull
     */
    private static long flowTag(OptionMapping option, ForumChannel forum, long currentTagId)
    {
        if(option == null)
            return currentTagId;
        return option.getAsString().equalsIgnoreCase(NO_TAG) ? ForumSupport.NO_STATUS : requireTag(forum, option.getAsString());
    }
    
    static long requireTag(ForumChannel forum, String name)
    {
        return forum.getAvailableTagsByName(name.trim(), true).stream().findFirst().map(ForumTag::getIdLong)
                .orElseThrow(() -> new InvalidSettingException("forumTagUnknown", name, 
                        forum.getAvailableTags().stream().map(ForumTag::getName).collect(Collectors.joining(" / "))));
    }
}
