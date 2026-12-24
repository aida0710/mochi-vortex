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
import com.jagrosh.vortex.custommessage.MessageTemplate;
import com.jagrosh.vortex.custommessage.TemplateVariable;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.level.LevelFormula;
import com.jagrosh.vortex.level.LevelReward;
import com.jagrosh.vortex.level.LevelSettings;
import com.jagrosh.vortex.level.LevelSettingsService;
import com.jagrosh.vortex.level.LevelUpNotification;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.components.label.Label;
import net.dv8tion.jda.api.components.textdisplay.TextDisplay;
import net.dv8tion.jda.api.components.textinput.TextInput;
import net.dv8tion.jda.api.components.textinput.TextInputStyle;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.callbacks.IReplyCallback;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandData;
import net.dv8tion.jda.api.modals.Modal;

/**
 * レベルの設定。設定画面の「レベル」と同じことができる。
 * スラッシュコマンドの引数には改行を入れられないので、通知の文面だけはモーダルで受け取る。
 */
public class LevelsCommand extends AdminCommand implements ModalCommand
{
    private final static String NAME = "levels";
    private final static String SHOW = "show";
    private final static String MESSAGE = "message";
    private final static String SECONDS_OPTION = "seconds";
    private final static String SQUARE_OPTION = "square";
    private final static String LINEAR_OPTION = "linear";
    private final static String CHANNEL_OPTION = "channel";
    private final static String LEVEL_OPTION = "level";
    private final static String ROLE_OPTION = "role";
    private final static String REMOVE_OPTION = "remove";
    private final static String TEMPLATE_INPUT = "template";
    private final static String MESSAGE_MODAL_ID = NAME + MODAL_ID_SEPARATOR + MESSAGE;
    // メッセージを送れるチャンネルと、投稿（スレッド）を持つチャンネル
    private final static List<ChannelType> CHAT_CHANNEL_TYPES = List.of(ChannelType.TEXT, ChannelType.NEWS, ChannelType.VOICE, ChannelType.STAGE, 
            ChannelType.FORUM, ChannelType.MEDIA);
    
    public LevelsCommand(Vortex vortex)
    {
        super(vortex);
    }

    @Override
    public SlashCommandData data()
    {
        return guildCommand(NAME, "Shows and changes the levels that members gain by chatting").addSubcommands(
                new SubcommandData(SHOW, "Shows the level settings"),
                new SubcommandData("on", "Starts counting chat messages as EXP"),
                new SubcommandData("off", "Stops counting chat messages (the EXP so far is kept)"),
                new SubcommandData("cooldown", "Sets how long to wait before the next message of a member is counted")
                        .addOptions(new OptionData(OptionType.INTEGER, SECONDS_OPTION, "Seconds (0 to count every message)", true)
                                .setRequiredRange(0, LevelSettings.MAX_COOLDOWN_SECONDS)),
                new SubcommandData("formula", "Sets the formula for the total EXP a level requires: A x level^2 + B x level")
                        .addOptions(coefficient(SQUARE_OPTION, "A, multiplied by the square of the level (keeps the current value if omitted)"), 
                                coefficient(LINEAR_OPTION, "B, multiplied by the level (keeps the current value if omitted)")),
                new SubcommandData("notify", "Sets the channel for level-up messages")
                        .addOptions(new OptionData(OptionType.CHANNEL, CHANNEL_OPTION, "Channel (omit to stop the messages)", false)
                                .setChannelTypes(ChannelType.TEXT)),
                new SubcommandData(MESSAGE, "Changes the level-up message (enter the text in the window that opens)"),
                new SubcommandData("addrole", "Adds a role given to members who reach a level, or changes its level")
                        .addOptions(new OptionData(OptionType.INTEGER, LEVEL_OPTION, "Level", true).setRequiredRange(1, LevelReward.MAX_LEVEL), 
                                new OptionData(OptionType.ROLE, ROLE_OPTION, "Role to give", true)),
                new SubcommandData("removerole", "Stops giving a role for a level (members who have it keep it)")
                        .addOptions(new OptionData(OptionType.ROLE, ROLE_OPTION, "Role to remove", true)),
                new SubcommandData("previousroles", "Sets whether roles for lower levels are removed when a higher level gives a role")
                        .addOption(OptionType.BOOLEAN, REMOVE_OPTION, "True to remove them, False to keep them", true),
                new SubcommandData("exclude", "Stops counting the messages of a channel and its threads")
                        .addOptions(chatChannel("Channel to exclude")),
                new SubcommandData("include", "Counts the messages of an excluded channel again")
                        .addOptions(chatChannel("Channel to count again")));
    }
    
    private static OptionData coefficient(String name, String description)
    {
        return new OptionData(OptionType.INTEGER, name, description, false).setRequiredRange(0, LevelFormula.MAX_COEFFICIENT);
    }
    
    private static OptionData chatChannel(String description)
    {
        return new OptionData(OptionType.CHANNEL, CHANNEL_OPTION, description, true).setChannelTypes(CHAT_CHANNEL_TYPES);
    }

    @Override
    public void execute(SlashCommandInteractionEvent event)
    {
        Localizer t = text(event);
        LevelSettings current = service().settings(event.getGuild());
        switch(event.getSubcommandName())
        {
            case SHOW -> event.reply(t.text("level.command.settings")).setEmbeds(new LevelSettingsListing(t).embed(current)).setAllowedMentions(Set.of()).queue();
            case MESSAGE -> event.replyModal(messageModal(current.notification(), t)).queue();
            default -> save(event, change(event, current), t);
        }
    }
    
    private LevelSettingsService service()
    {
        return vortex.getLevelSettingsService();
    }
    
    /**
     * @return 保存したらtrue。断ったときは、その理由を返事する
     */
    private <E extends IReplyCallback> void save(E event, LevelSettings changed, Localizer t)
    {
        try
        {
            service().replaceSettings(event.getGuild(), event.getMember(), changed);
            event.reply(Replies.success(t.text("level.command.saved")))
                    .setEmbeds(new LevelSettingsListing(t).embed(service().settings(event.getGuild())))
                    .setAllowedMentions(Set.of())
                    .queue();
        }
        catch(InvalidSettingException invalid)
        {
            event.reply(Replies.error(invalid.describe(t))).setAllowedMentions(Set.of()).queue();
        }
    }
    
    private static LevelSettings change(SlashCommandInteractionEvent event, LevelSettings current)
    {
        return switch(event.getSubcommandName())
        {
            case "on" -> current.withEnabled(true);
            case "off" -> current.withEnabled(false);
            case "cooldown" -> current.withCooldownSeconds(event.getOption(SECONDS_OPTION, OptionMapping::getAsInt));
            case "formula" -> current.withFormula(new LevelFormula(
                    event.getOption(SQUARE_OPTION, current.formula().squareCoefficient(), OptionMapping::getAsInt), 
                    event.getOption(LINEAR_OPTION, current.formula().linearCoefficient(), OptionMapping::getAsInt)));
            case "notify" -> current.withNotification(current.notification().withChannel(
                    event.getOption(CHANNEL_OPTION, LevelUpNotification.NO_CHANNEL, option -> option.getAsChannel().getIdLong())));
            case "addrole" -> current.withRewards(withReward(current.rewards(), 
                    new LevelReward(event.getOption(LEVEL_OPTION, OptionMapping::getAsInt), chosenRoleId(event))));
            case "removerole" -> current.withRewards(withoutRole(current.rewards(), chosenRoleId(event)));
            case "previousroles" -> current.withRemovesPreviousRewards(event.getOption(REMOVE_OPTION, OptionMapping::getAsBoolean));
            case "exclude" -> current.withExcludedChannels(withChannel(current.excludedChannelIds(), chosenChannelId(event)));
            case "include" -> current.withExcludedChannels(withoutChannel(current.excludedChannelIds(), chosenChannelId(event)));
            default -> throw new IllegalArgumentException("Unknown subcommand: " + event.getSubcommandName());
        };
    }
    
    private static long chosenRoleId(SlashCommandInteractionEvent event)
    {
        return event.getOption(ROLE_OPTION, option -> option.getAsRole().getIdLong());
    }
    
    private static long chosenChannelId(SlashCommandInteractionEvent event)
    {
        return event.getOption(CHANNEL_OPTION, option -> option.getAsChannel().getIdLong());
    }
    
    private static List<LevelReward> withReward(List<LevelReward> rewards, LevelReward added)
    {
        List<LevelReward> changed = new ArrayList<>(withoutRole(rewards, added.roleId()));
        changed.add(added);
        return changed;
    }
    
    private static List<LevelReward> withoutRole(List<LevelReward> rewards, long roleId)
    {
        return rewards.stream().filter(reward -> reward.roleId() != roleId).collect(Collectors.toList());
    }
    
    private static List<Long> withChannel(List<Long> channelIds, long added)
    {
        List<Long> changed = new ArrayList<>(withoutChannel(channelIds, added));
        changed.add(added);
        return changed;
    }
    
    private static List<Long> withoutChannel(List<Long> channelIds, long removed)
    {
        return channelIds.stream().filter(channelId -> channelId != removed).collect(Collectors.toList());
    }
    
    // ---- 通知の文面
    
    private static Modal messageModal(LevelUpNotification notification, Localizer t)
    {
        TextInput template = TextInput.create(TEMPLATE_INPUT, TextInputStyle.PARAGRAPH)
                .setRequired(false)
                .setMaxLength(MessageTemplate.MAX_LENGTH)
                .setValue(notification.template(t).text())
                .build();
        String variables = LevelUpNotification.VARIABLES.stream().map(TemplateVariable::placeholder).map(name -> "`" + name + "`").collect(Collectors.joining(" "));
        return Modal.create(MESSAGE_MODAL_ID, t.text("level.modal.title"))
                .addComponents(TextDisplay.of(t.text("level.modal.summary", variables)), Label.of(t.text("level.listing.message"), template))
                .build();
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
        LevelSettings current = service().settings(event.getGuild());
        String message = event.getValue(TEMPLATE_INPUT).getAsString();
        save(event, current.withNotification(LevelUpNotification.ofInput(current.notification().channelId(), message, t)), t);
    }
}
