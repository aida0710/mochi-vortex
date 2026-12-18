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
import com.jagrosh.vortex.commands.ModalCommand;
import com.jagrosh.vortex.commands.Replies;
import com.jagrosh.vortex.config.InvalidSettingException;
import com.jagrosh.vortex.custommessage.CustomMessage;
import com.jagrosh.vortex.custommessage.CustomMessageEvent;
import com.jagrosh.vortex.custommessage.CustomMessageService;
import com.jagrosh.vortex.custommessage.MessageTemplate;
import com.jagrosh.vortex.custommessage.StandardLogGroup;
import com.jagrosh.vortex.i18n.Localizer;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.components.label.Label;
import net.dv8tion.jda.api.components.textdisplay.TextDisplay;
import net.dv8tion.jda.api.components.textinput.TextInput;
import net.dv8tion.jda.api.components.textinput.TextInputStyle;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.unions.GuildChannelUnion;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandData;
import net.dv8tion.jda.api.modals.Modal;

/**
 * カスタムメッセージの一覧・追加・変更・削除と、標準のログの追加。設定画面の「カスタムメッセージ」と同じことができる。
 * スラッシュコマンドの引数には改行を入れられないので、文面だけはモーダルで受け取る。
 */
public class CustomMessageCommand extends AdminCommand implements ModalCommand
{
    private final static String NAME = "custommessage";
    private final static String NUMBER_OPTION = "number";
    private final static String EVENT_OPTION = "event";
    private final static String CHANNEL_OPTION = "channel";
    private final static String DM_OPTION = "dm";
    private final static String ENABLED_OPTION = "enabled";
    private final static String TEMPLATE_INPUT = "template";
    // イベントの選択肢の名前（英語。日本語訳は command_descriptions_ja.properties）
    private final static Map<CustomMessageEvent, String> EVENT_CHOICE_NAMES = new EnumMap<>(Map.ofEntries(
            Map.entry(CustomMessageEvent.MEMBER_JOIN, "Member joins"),
            Map.entry(CustomMessageEvent.MEMBER_LEAVE, "Member leaves (including kicks and bans)"),
            Map.entry(CustomMessageEvent.NAME_CHANGE, "Username changes"),
            Map.entry(CustomMessageEvent.DISPLAY_NAME_CHANGE, "Display name changes"),
            Map.entry(CustomMessageEvent.MESSAGE_EDIT, "Message is edited"),
            Map.entry(CustomMessageEvent.MESSAGE_DELETE, "Message is deleted"),
            Map.entry(CustomMessageEvent.MESSAGE_BULK_DELETE, "Messages are deleted in bulk"),
            Map.entry(CustomMessageEvent.VOICE_JOIN, "Member joins a voice channel"),
            Map.entry(CustomMessageEvent.VOICE_MOVE, "Member moves between voice channels"),
            Map.entry(CustomMessageEvent.VOICE_LEAVE, "Member leaves a voice channel"),
            Map.entry(CustomMessageEvent.AVATAR_CHANGE, "Avatar changes"),
            Map.entry(CustomMessageEvent.LINK_REDIRECT, "Link redirects found (AutoMod)")));
    // 標準のログの、記録する内容ごとの引数の説明（英語）
    private final static Map<StandardLogGroup, String> GROUP_OPTION_DESCRIPTIONS = new EnumMap<>(Map.of(
            StandardLogGroup.MESSAGES, "Log edited and deleted messages, bulk deletions and link redirects (default: true)",
            StandardLogGroup.MEMBERS, "Log joins, leaves, and username and display name changes (default: true)",
            StandardLogGroup.VOICE, "Log joins, moves and leaves in voice channels (default: true)",
            StandardLogGroup.AVATAR, "Log avatar changes (default: true)"));
    
    /**
     * @param channelId 送信先のチャンネル。本人へのDMなら CustomMessage.NO_CHANNEL
     */
    record Destination(long channelId, boolean directMessage) {}
    
    public CustomMessageCommand(Vortex vortex)
    {
        super(vortex);
    }

    @Override
    public SlashCommandData data()
    {
        SubcommandData standardLogs = new SubcommandData("standardlogs", "Adds logs of edited and deleted messages, joins, leaves and more at once")
                .addOptions(channel("Channel to send the logs to", true));
        for(StandardLogGroup group: StandardLogGroup.values())
            standardLogs.addOption(OptionType.BOOLEAN, group.key, GROUP_OPTION_DESCRIPTIONS.get(group), false);
        return guildCommand(NAME, "Sets messages sent when members join or leave, messages are edited, and more").addSubcommands(
                new SubcommandData("list", "Shows the registered messages"),
                new SubcommandData("show", "Shows the full text of a message").addOptions(number()),
                new SubcommandData("add", "Adds a message (enter the text in the window that opens)")
                        .addOptions(event("Event that sends the message", true), channel("Channel to send the message to", false))
                        .addOption(OptionType.BOOLEAN, DM_OPTION, "Send it to the member who joined by DM (member joins only)", false),
                new SubcommandData("edit", "Changes the event, destination or text of a message (enter the text in the window that opens)")
                        .addOptions(number(), event("New event that sends the message (keeps the current one if omitted)", false), 
                                channel("New channel to send the message to (keeps the current one if omitted)", false))
                        .addOption(OptionType.BOOLEAN, DM_OPTION, "Send it to the member who joined by DM instead (member joins only)", false),
                new SubcommandData("remove", "Removes a message").addOptions(number()),
                standardLogs,
                new SubcommandData("pausejoins", "Sets whether join messages are paused during raid mode")
                        .addOption(OptionType.BOOLEAN, ENABLED_OPTION, "Whether to pause join messages during raid mode", true));
    }
    
    private static OptionData number()
    {
        return new OptionData(OptionType.INTEGER, NUMBER_OPTION, "Number of the message (as shown by /custommessage list)", true)
                .setRequiredRange(1, CustomMessageService.MAX_MESSAGES);
    }
    
    private static OptionData event(String description, boolean required)
    {
        OptionData event = new OptionData(OptionType.STRING, EVENT_OPTION, description, required);
        EVENT_CHOICE_NAMES.forEach((messageEvent, name) -> event.addChoice(name, messageEvent.key));
        return event;
    }
    
    private static OptionData channel(String description, boolean required)
    {
        return new OptionData(OptionType.CHANNEL, CHANNEL_OPTION, description, required).setChannelTypes(ChannelType.TEXT);
    }

    @Override
    public void execute(SlashCommandInteractionEvent event)
    {
        Localizer t = text(event);
        try
        {
            switch(event.getSubcommandName())
            {
                case "list" -> replyList(event, t);
                case "show" -> replyShow(event, t);
                case "add" -> openAddModal(event, t);
                case "edit" -> openEditModal(event, t);
                case "remove" -> remove(event, t);
                case "standardlogs" -> addStandardLogs(event, t);
                default -> setPauseJoins(event, t);
            }
        }
        catch(InvalidSettingException invalid)
        {
            event.reply(Replies.error(invalid.describe(t))).queue();
        }
    }
    
    private CustomMessageService service()
    {
        return vortex.getCustomMessageService();
    }
    
    private void replyList(SlashCommandInteractionEvent event, Localizer t)
    {
        Guild guild = event.getGuild();
        List<CustomMessage> messages = service().messages(guild);
        String pauseJoins = t.text(service().pausesJoinMessagesInRaid(guild) ? "custommessage.list.pauseJoinsOn" : "custommessage.list.pauseJoinsOff");
        if(messages.isEmpty())
        {
            event.reply(Replies.success(t.text("custommessage.list.empty") + "\n" + pauseJoins)).queue();
            return;
        }
        event.reply(Replies.success(t.text("custommessage.list.title", messages.size(), CustomMessageService.MAX_MESSAGES) + "\n" + pauseJoins))
                .setEmbeds(new EmbedBuilder()
                        .setDescription(CustomMessageListing.list(messages, t))
                        .setColor(guild.getSelfMember().getColor())
                        .build())
                .setAllowedMentions(Set.of())
                .queue();
    }
    
    private void replyShow(SlashCommandInteractionEvent event, Localizer t)
    {
        int number = event.getOption(NUMBER_OPTION, OptionMapping::getAsInt);
        CustomMessage message = service().message(event.getGuild(), number);
        event.reply(CustomMessageListing.summary(number, message, t))
                .setEmbeds(templateEmbed(t.text("custommessage.template"), message.template().text()))
                .setAllowedMentions(Set.of())
                .queue();
    }
    
    private void openAddModal(SlashCommandInteractionEvent event, Localizer t)
    {
        Guild guild = event.getGuild();
        CustomMessageEvent messageEvent = chosenEvent(event);
        int number = service().messages(guild).size() + 1;
        Destination destination = chosenDestination(event);
        if(destination == null)
            throw new InvalidSettingException("customMessageChannel", number);
        CustomMessage draft = new CustomMessage(messageEvent, destination.channelId(), destination.directMessage(), messageEvent.initialTemplate(t));
        // 文面を入力してもらう前に、送れない送信先や上限を断る
        service().checkExceptTemplate(guild, event.getMember(), draft, number);
        event.replyModal(templateModal(CustomMessageModalId.forNew(NAME, draft), t.text("custommessage.modal.addTitle"), draft, guild, t)).queue();
    }
    
    private void openEditModal(SlashCommandInteractionEvent event, Localizer t)
    {
        Guild guild = event.getGuild();
        int number = event.getOption(NUMBER_OPTION, OptionMapping::getAsInt);
        CustomMessage current = service().message(guild, number);
        CustomMessage edited = edited(current, chosenEvent(event), chosenDestination(event), t);
        service().checkExceptTemplate(guild, event.getMember(), edited, number);
        event.replyModal(templateModal(CustomMessageModalId.forEdit(NAME, number, current, edited), 
                t.text("custommessage.modal.editTitle", number), edited, guild, t)).queue();
    }
    
    /**
     * @param newEvent       引数で指定されたイベント。指定が無ければnull
     * @param newDestination 引数で指定された送信先。指定が無ければnull
     * @return 引数のとおりに変えた登録。設定画面と同じく、イベントを変えたときに文面が前のイベントの最初の文面のままなら、
     *         新しいイベントの最初の文面にする
     */
    static CustomMessage edited(CustomMessage current, CustomMessageEvent newEvent, Destination newDestination, Localizer t)
    {
        boolean isInitialTemplate = current.template().equals(current.event().initialTemplate(t));
        CustomMessageEvent messageEvent = newEvent == null ? current.event() : newEvent;
        MessageTemplate template = newEvent != null && isInitialTemplate ? newEvent.initialTemplate(t) : current.template();
        Destination destination = newDestination == null ? new Destination(current.channelId(), current.directMessage()) : newDestination;
        return new CustomMessage(messageEvent, destination.channelId(), destination.directMessage(), template);
    }
    
    /**
     * @return 引数で指定されたイベント。指定が無ければnull
     */
    private static CustomMessageEvent chosenEvent(SlashCommandInteractionEvent event)
    {
        String eventKey = event.getOption(EVENT_OPTION, OptionMapping::getAsString);
        if(eventKey == null)
            return null;
        CustomMessageEvent messageEvent = CustomMessageEvent.ofKey(eventKey);
        if(messageEvent == null)
            throw new InvalidSettingException("unknownCustomMessageEvent", eventKey);
        return messageEvent;
    }
    
    /**
     * @return 引数で指定された送信先。チャンネルもDMも指定されていなければnull
     */
    private static Destination chosenDestination(SlashCommandInteractionEvent event)
    {
        GuildChannelUnion channel = event.getOption(CHANNEL_OPTION, OptionMapping::getAsChannel);
        boolean directMessage = event.getOption(DM_OPTION, false, OptionMapping::getAsBoolean);
        if(channel != null && directMessage)
            throw new InvalidSettingException("customMessageTwoDestinations");
        if(directMessage)
            return new Destination(CustomMessage.NO_CHANNEL, true);
        return channel == null ? null : new Destination(channel.getIdLong(), false);
    }
    
    /**
     * @param message 保存する登録。文面は、モーダルの入力欄に最初から入れておく
     */
    static Modal templateModal(CustomMessageModalId id, String title, CustomMessage message, Guild guild, Localizer t)
    {
        TextInput template = TextInput.create(TEMPLATE_INPUT, TextInputStyle.PARAGRAPH)
                .setRequiredRange(1, MessageTemplate.MAX_LENGTH)
                .setValue(message.template().text())
                .build();
        String variables = message.event().variables.stream().map(variable -> "`{" + variable.name + "}`").collect(Collectors.joining(" "));
        String summary = t.text("custommessage.modal.summary", CustomMessageListing.eventName(message.event(), t), 
                destinationName(message, guild, t), variables);
        return Modal.create(id.encode(), title)
                .addComponents(TextDisplay.of(summary), Label.of(t.text("custommessage.template"), template))
                .build();
    }
    
    /**
     * @return 「#チャンネル名」か、本人へのDM（モーダルの中ではチャンネルのメンションが名前で表示されないため）
     */
    private static String destinationName(CustomMessage message, Guild guild, Localizer t)
    {
        if(message.directMessage())
            return t.text("custommessage.destination.dm");
        TextChannel channel = guild.getTextChannelById(message.channelId());
        return channel == null ? t.text("custommessage.unknown") : "#" + channel.getName();
    }

    @Override
    public boolean isAllowed(ModalInteractionEvent event)
    {
        return canManageServer(event.getMember());
    }

    @Override
    public void onModal(ModalInteractionEvent event)
    {
        Localizer t = vortex.localizer(event.getGuild());
        CustomMessageModalId id = CustomMessageModalId.decode(event.getModalId());
        if(id == null)
            throw new IllegalStateException("Unknown modal id: " + event.getModalId());
        String text = event.getValue(TEMPLATE_INPUT).getAsString();
        CustomMessage message = new CustomMessage(id.event(), id.channelId(), id.directMessage(), new MessageTemplate(text));
        try
        {
            int number = id.isNew() ? addMessage(event, message) : replaceMessage(event, id, message);
            event.reply(Replies.success(t.text(id.isNew() ? "custommessage.added" : "custommessage.edited", 
                            number, CustomMessageListing.eventName(message.event(), t), CustomMessageListing.destination(message, t))))
                    .setAllowedMentions(Set.of())
                    .queue();
        }
        catch(InvalidSettingException invalid)
        {
            // 断ると入力した文面が消えるので、返事に付けて、写して直せるようにする
            event.reply(Replies.error(invalid.describe(t)))
                    .setEmbeds(templateEmbed(t.text("custommessage.typedText"), text))
                    .setEphemeral(true)
                    .setAllowedMentions(Set.of())
                    .queue();
        }
    }
    
    /**
     * 文面の全文を埋め込みに入れる。本文（2000文字まで）では、最も長い文面が収まらないことがあるため。
     */
    private static MessageEmbed templateEmbed(String title, String text)
    {
        return new EmbedBuilder().setTitle(title).setDescription(CustomMessageListing.codeBlock(text)).build();
    }
    
    /**
     * @return 追加した登録の番号
     */
    private int addMessage(ModalInteractionEvent event, CustomMessage message)
    {
        service().addMessage(event.getGuild(), event.getMember(), message);
        return service().messages(event.getGuild()).size();
    }
    
    /**
     * @return 置き換えた登録の番号
     */
    private int replaceMessage(ModalInteractionEvent event, CustomMessageModalId id, CustomMessage replacement)
    {
        List<CustomMessage> messages = service().messages(event.getGuild());
        boolean isUnchanged = id.number() <= messages.size() 
                && CustomMessageModalId.fingerprint(messages.get(id.number() - 1)).equals(id.fingerprint());
        if(!isUnchanged)
            throw new InvalidSettingException("customMessageChanged", id.number());
        service().replaceMessage(event.getGuild(), event.getMember(), id.number(), messages.get(id.number() - 1), replacement);
        return id.number();
    }
    
    private void remove(SlashCommandInteractionEvent event, Localizer t)
    {
        int number = event.getOption(NUMBER_OPTION, OptionMapping::getAsInt);
        CustomMessage removed = service().removeMessage(event.getGuild(), number);
        event.reply(Replies.success(t.text("custommessage.removed", number, CustomMessageListing.eventName(removed.event(), t), 
                        CustomMessageListing.destination(removed, t))))
                .setAllowedMentions(Set.of())
                .queue();
    }
    
    private void addStandardLogs(SlashCommandInteractionEvent event, Localizer t)
    {
        TextChannel channel = event.getOption(CHANNEL_OPTION, option -> option.getAsChannel().asTextChannel());
        Set<StandardLogGroup> groups = EnumSet.noneOf(StandardLogGroup.class);
        for(StandardLogGroup group: StandardLogGroup.values())
            if(event.getOption(group.key, true, OptionMapping::getAsBoolean))
                groups.add(group);
        if(groups.isEmpty())
        {
            event.reply(Replies.warning(t.text("custommessage.standardLogs.noGroups"))).queue();
            return;
        }
        List<CustomMessage> added = service().addStandardLogs(event.getGuild(), event.getMember(), channel.getIdLong(), groups, t);
        event.reply(added.isEmpty() 
                ? Replies.warning(t.text("custommessage.standardLogs.alreadyAdded", channel.getAsMention()))
                : Replies.success(t.text("custommessage.standardLogs.added", added.size(), channel.getAsMention()))).queue();
    }
    
    private void setPauseJoins(SlashCommandInteractionEvent event, Localizer t)
    {
        boolean pauses = event.getOption(ENABLED_OPTION, OptionMapping::getAsBoolean);
        service().setPausesJoinMessagesInRaid(event.getGuild(), pauses);
        event.reply(Replies.success(t.text(pauses ? "custommessage.pauseJoins.on" : "custommessage.pauseJoins.off"))).queue();
    }
}
