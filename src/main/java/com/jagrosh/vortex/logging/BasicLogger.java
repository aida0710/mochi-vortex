/*
 * Copyright 2018 John Grosh (jagrosh).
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
package com.jagrosh.vortex.logging;

import com.jagrosh.vortex.Emoji;
import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.custommessage.CustomMessageEvent;
import com.jagrosh.vortex.custommessage.CustomMessageSender;
import com.jagrosh.vortex.custommessage.TemplateValues;
import com.jagrosh.vortex.custommessage.TemplateVariable;
import com.jagrosh.vortex.database.managers.GuildToggleManager.GuildToggle;
import com.jagrosh.vortex.i18n.Localizer;
import java.util.function.Function;
import com.jagrosh.vortex.logging.MessageCache.CachedMessage;
import com.jagrosh.vortex.utils.FormatUtil;
import com.jagrosh.vortex.utils.LogUtil;
import com.jagrosh.vortex.utils.Usage;
import com.typesafe.config.Config;
import java.awt.Color;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.PermissionOverride;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.middleman.AudioChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildMessageChannel;
import net.dv8tion.jda.api.events.guild.member.GuildMemberJoinEvent;
import net.dv8tion.jda.api.events.guild.member.GuildMemberRemoveEvent;
import net.dv8tion.jda.api.events.guild.voice.GuildVoiceUpdateEvent;
import net.dv8tion.jda.api.events.user.update.UserUpdateAvatarEvent;
import net.dv8tion.jda.api.events.user.update.UserUpdateGlobalNameEvent;
import net.dv8tion.jda.api.events.user.update.UserUpdateNameEvent;
import net.dv8tion.jda.api.exceptions.PermissionException;
import net.dv8tion.jda.api.utils.FileUpload;
import net.dv8tion.jda.api.utils.ImageFormat;

/**
 *
 * @author John Grosh (john.a.grosh@gmail.com)
 */
public class BasicLogger
{
    private final static String EDIT = "\u26A0"; // ⚠
    private final static String DELETE = "\u274C"; // ❌
    private final static String BULK_DELETE = "\uD83D\uDEAE"; // 🚮
    private final static String REDIRECT = "\uD83D\uDD00"; // 🔀
    private final static String REDIR_MID = "\uD83D\uDD39"; // 🔹
    private final static String REDIR_END = "\uD83D\uDD37"; // 🔷
    private final static String NAME = "\uD83D\uDCDB"; // 📛
    private final static String JOIN = "\uD83D\uDCE5"; // 📥
    private final static String NEW = "\uD83C\uDD95"; // 🆕
    private final static String LEAVE = "\uD83D\uDCE4"; // 📤
    private final static String AVATAR = "\uD83D\uDDBC"; // 🖼
    
    // 作成からこの秒数以内のアカウントの参加には「NEW」を付ける
    private final static int NEW_ACCOUNT_SECONDS = 16*60;
    // 編集ログの説明欄に「From」と「To」を並べられる長さ。超えたら「To」をフィールドへ分ける
    private final static int EDIT_DESCRIPTION_LIMIT = 2048;
    
    private final static String DELETED_MESSAGES_FILE = "DeletedMessages.txt";
    private final static String AVATAR_CHANGE_FILE = "AvatarChange.png";
    
    private final Vortex vortex;
    private final AvatarSaver avatarSaver;
    private final CustomMessageSender customMessages;
    private final Usage usage = new Usage();
    
    public BasicLogger(Vortex vortex, Config config)
    {
        this.vortex = vortex;
        this.avatarSaver = new AvatarSaver(config);
        this.customMessages = new CustomMessageSender(vortex);
    }
    
    public Usage getUsage()
    {
        return usage;
    }
    
    private void log(OffsetDateTime now, TextChannel tc, String emote, String message, MessageEmbed embed)
    {
        try
        {
            usage.increment(tc.getGuild().getIdLong());
            var action = tc.sendMessage(logLine(now, tc, emote, message));
            if(embed!=null)
                action.setEmbeds(embed);
            action.queue();
        }
        catch(PermissionException ignore) {}
    }
    
    private void logFile(OffsetDateTime now, TextChannel tc, String emote, String message, byte[] file, String filename)
    {
        try
        {
            usage.increment(tc.getGuild().getIdLong());
            tc.sendMessage(logLine(now, tc, emote, message)).addFiles(FileUpload.fromData(file, filename)).queue();
        }
        catch(PermissionException ignore) {}
    }
    
    private String logLine(OffsetDateTime now, TextChannel tc, String emote, String message)
    {
        return FormatUtil.filterEveryone(LogUtil.basiclogFormat(now, vortex.getDatabase().settings.getSettings(tc.getGuild()).getTimezone(), emote, message));
    }
    
    /**
     * サーバーの管理者は、チャンネルでBotの「メッセージ履歴を読む」を拒否すると、そのチャンネルをメッセージログの対象から外せる。
     * スレッドとフォーラムの投稿は自分の権限設定を持たないので、親チャンネルの設定を見る。
     */
    private static boolean isMessageLogDisabled(GuildMessageChannel channel)
    {
        PermissionOverride override = channel.getPermissionContainer().getPermissionOverride(channel.getGuild().getSelfMember());
        return override!=null && override.getDenied().contains(Permission.MESSAGE_HISTORY);
    }
    
    // Message Logs
    
    public void logMessageEdit(Message newMessage, CachedMessage oldMessage)
    {
        if(oldMessage==null)
            return;
        GuildMessageChannel source = newMessage.getGuildChannel();
        if(isMessageLogDisabled(source))
            return;
        Guild guild = newMessage.getGuild();
        TextChannel tc = vortex.getDatabase().settings.getSettings(guild).getMessageLogChannel(guild);
        if(tc==null && !customMessages.hasMessages(guild, CustomMessageEvent.MESSAGE_EDIT))
            return;
        if(newMessage.getContentRaw().equals(oldMessage.getContentRaw()))
            return;
        Localizer t = vortex.localizer(guild);
        EmbedBuilder edit = new EmbedBuilder()
                .setColor(Color.YELLOW)
                .appendDescription(t.text("basiclog.from"))
                .appendDescription(FormatUtil.formatMessage(oldMessage));
        String newm = FormatUtil.formatMessage(newMessage);
        if(edit.getDescriptionBuilder().length()+9+newm.length()>EDIT_DESCRIPTION_LIMIT)
            edit.addField(t.text("basiclog.toTitle"), newm.length()>MessageEmbed.VALUE_MAX_LENGTH ? newm.substring(0,MessageEmbed.VALUE_MAX_LENGTH-8)+" (...)" : newm, false);
        else
            edit.appendDescription("\n"+t.text("basiclog.to")+newm);
        MessageEmbed embed = edit.build();
        if(tc!=null)
            log(newMessage.getTimeEdited()==null ? newMessage.getTimeCreated(): newMessage.getTimeEdited(), tc, EDIT, 
                    t.text("basiclog.edited", FormatUtil.formatFullUser(newMessage.getAuthor()), source.getAsMention()), embed);
        if(customMessages.hasMessages(guild, CustomMessageEvent.MESSAGE_EDIT))
            customMessages.send(guild, CustomMessageEvent.MESSAGE_EDIT, 
                    customMessages.userValues(guild, newMessage.getAuthor()).put(TemplateVariable.CHANNEL, source.getAsMention()), 
                    action -> action.setEmbeds(embed));
    }
    
    public void logMessageDelete(CachedMessage oldMessage)
    {
        if(oldMessage==null)
            return;
        Guild guild = oldMessage.getGuild(vortex.getShardManager());
        if(guild==null)
            return;
        GuildMessageChannel source = oldMessage.getChannel(guild);
        if(source==null || isMessageLogDisabled(source))
            return;
        logSingleDelete(source, oldMessage);
    }
    
    private void logSingleDelete(GuildMessageChannel source, CachedMessage deleted)
    {
        Guild guild = source.getGuild();
        TextChannel tc = vortex.getDatabase().settings.getSettings(guild).getMessageLogChannel(guild);
        boolean hasCustomMessages = customMessages.hasMessages(guild, CustomMessageEvent.MESSAGE_DELETE);
        if(tc==null && !hasCustomMessages)
            return;
        String formatted = FormatUtil.formatMessage(deleted);
        if(formatted.isEmpty())
            return;
        MessageEmbed embed = new EmbedBuilder()
                .setColor(Color.RED)
                .appendDescription(formatted)
                .build();
        User author = deleted.getAuthor(vortex.getShardManager());
        if(tc!=null)
        {
            String user = author==null ? FormatUtil.formatCachedMessageFullUser(deleted) : FormatUtil.formatFullUser(author);
            log(OffsetDateTime.now(), tc, DELETE, vortex.localizer(guild).text("basiclog.deleted", user, source.getAsMention()), embed);
        }
        if(hasCustomMessages)
        {
            TemplateValues values = author==null 
                    ? customMessages.formerUserValues(guild, deleted.getAuthorId(), deleted.getUsername()) 
                    : customMessages.userValues(guild, author);
            customMessages.send(guild, CustomMessageEvent.MESSAGE_DELETE, values.put(TemplateVariable.CHANNEL, source.getAsMention()), 
                    action -> action.setEmbeds(embed));
        }
    }
    
    public void logMessageBulkDelete(List<CachedMessage> messages, int count, GuildMessageChannel source)
    {
        if(count==0 || messages.isEmpty())
            return;
        if(isMessageLogDisabled(source))
            return;
        if(messages.size()==1)
        {
            logSingleDelete(source, messages.get(0));
            return;
        }
        Guild guild = source.getGuild();
        TextChannel tc = vortex.getDatabase().settings.getSettings(guild).getMessageLogChannel(guild);
        boolean hasCustomMessages = customMessages.hasMessages(guild, CustomMessageEvent.MESSAGE_BULK_DELETE);
        if(tc==null && !hasCustomMessages)
            return;
        Localizer t = vortex.localizer(guild);
        byte[] deletedText = LogUtil.logCachedMessagesForwards(t.text("basiclog.deletedMessagesTitle"), messages, vortex.getShardManager()).getBytes(StandardCharsets.UTF_8);
        if(tc!=null)
            logFile(OffsetDateTime.now(), tc, BULK_DELETE, t.text("basiclog.bulkDeleted", count, source.getAsMention(), messages.size()), 
                    deletedText, DELETED_MESSAGES_FILE);
        if(hasCustomMessages)
            customMessages.send(guild, CustomMessageEvent.MESSAGE_BULK_DELETE, 
                    customMessages.commonValues(guild)
                            .put(TemplateVariable.CHANNEL, source.getAsMention())
                            .put(TemplateVariable.COUNT, count)
                            .put(TemplateVariable.LOGGED_COUNT, messages.size()), 
                    action -> action.addFiles(FileUpload.fromData(deletedText, DELETED_MESSAGES_FILE)));
    }
    
    public void logRedirectPath(Message message, String link, List<String> redirects)
    {
        TextChannel tc = vortex.getDatabase().settings.getSettings(message.getGuild()).getMessageLogChannel(message.getGuild());
        if(tc==null)
            return;
        StringBuilder sb = new StringBuilder(REDIR_END+" **"+link+"**");
        for(int i=0; i<redirects.size(); i++)
            sb.append("\n").append(redirects.size()-1==i ? REDIR_END + " **" : REDIR_MID).append(redirects.get(i)).append(redirects.size()-1==i ? "**" : "");
        log(OffsetDateTime.now(), tc, REDIRECT, 
                vortex.localizer(message.getGuild()).text("basiclog.redirects", FormatUtil.formatFullUser(message.getAuthor()), message.getGuildChannel().getAsMention()), 
                new EmbedBuilder().setColor(Color.BLUE.brighter().brighter()).appendDescription(sb.toString()).build());
    }
    
    
    // Server Logs
    
    public void logNameChange(UserUpdateNameEvent event)
    {
        logToServerLogsOf(event.getUser(), t -> t.text("basiclog.nameChanged", FormatUtil.formatName(event.getOldName()), 
                event.getUser().getId(), FormatUtil.formatUser(event.getUser())));
        sendNameChange(event.getUser(), CustomMessageEvent.NAME_CHANGE, event.getOldName(), event.getNewName());
    }
    
    public void logGlobalNameChange(UserUpdateGlobalNameEvent event)
    {
        logToServerLogsOf(event.getUser(), t -> t.text("basiclog.displayNameChanged", FormatUtil.formatFullUser(event.getUser()), 
                displayName(t, event.getOldGlobalName()), displayName(t, event.getNewGlobalName())));
        sendNameChange(event.getUser(), CustomMessageEvent.DISPLAY_NAME_CHANGE, event.getOldGlobalName(), event.getNewGlobalName());
    }
    
    /**
     * そのユーザーがいるサーバーすべてで、名前の変更に登録されたカスタムメッセージを送る。
     *
     * @param before 変更前の名前。設定されていなかったならnull
     * @param after  変更後の名前。設定を外したならnull
     */
    private void sendNameChange(User user, CustomMessageEvent nameEvent, String before, String after)
    {
        for(Guild guild: user.getMutualGuilds())
        {
            if(!customMessages.hasMessages(guild, nameEvent))
                continue;
            String none = vortex.localizer(guild).text("display.none");
            customMessages.send(guild, nameEvent, customMessages.userValues(guild, user)
                    .putName(TemplateVariable.BEFORE, before==null ? none : before)
                    .putName(TemplateVariable.AFTER, after==null ? none : after));
        }
    }
    
    private static String displayName(Localizer t, String globalName)
    {
        return globalName==null ? t.text("basiclog.noDisplayName") : FormatUtil.formatName(globalName);
    }
    
    /**
     * 名前の変更はサーバーに属さないイベントなので、そのユーザーがいるサーバーすべてのサーバーログに出す。
     *
     * @param message サーバーごとの言語で、ログに書く文を作る関数
     */
    private void logToServerLogsOf(User user, Function<Localizer, String> message)
    {
        OffsetDateTime now = OffsetDateTime.now();
        user.getMutualGuilds().stream()
            .map(guild -> vortex.getDatabase().settings.getSettings(guild).getServerLogChannel(guild))
            .filter(tc -> tc!=null)
            .forEachOrdered(tc -> log(now, tc, NAME, message.apply(vortex.localizer(tc.getGuild())), null));
    }
    
    /**
     * 参加のカスタムメッセージを送る。参加によってレイドモードが切り替わることがあるので、AutoModの処理の後に呼ぶ。
     */
    public void sendJoinMessages(GuildMemberJoinEvent event)
    {
        Guild guild = event.getGuild();
        boolean inRaidMode = vortex.getDatabase().settings.getSettings(guild).isInRaidMode();
        // レイドモード中の参加者はキックされる。大量のDMを一度に送ると、Bot自体がDiscordから制限されることがあるので、DMは常に止める
        if(!inRaidMode)
            customMessages.sendJoinDirectMessages(guild, event.getUser());
        if(!customMessages.hasMessages(guild, CustomMessageEvent.MEMBER_JOIN))
            return;
        if(inRaidMode && vortex.getDatabase().toggles.isEnabled(guild, GuildToggle.PAUSE_JOIN_MESSAGES_IN_RAID))
            return;
        customMessages.send(guild, CustomMessageEvent.MEMBER_JOIN, customMessages.joinValues(guild, event.getUser()));
    }
    
    public void logGuildJoin(GuildMemberJoinEvent event)
    {
        Guild guild = event.getGuild();
        TextChannel tc = vortex.getDatabase().settings.getSettings(guild).getServerLogChannel(guild);
        if(tc==null)
            return;
        OffsetDateTime now = OffsetDateTime.now();
        long seconds = event.getUser().getTimeCreated().until(now, ChronoUnit.SECONDS);
        log(now, tc, JOIN, vortex.localizer(guild).text("basiclog.joined", FormatUtil.formatFullUser(event.getUser()), 
                seconds<NEW_ACCOUNT_SECONDS ? NEW : "", event.getUser().getTimeCreated().format(DateTimeFormatter.RFC_1123_DATE_TIME), 
                FormatUtil.secondsToTimeCompact(seconds)), null);
    }
    
    public void logGuildLeave(GuildMemberRemoveEvent event)
    {
        Guild guild = event.getGuild();
        if(customMessages.hasMessages(guild, CustomMessageEvent.MEMBER_LEAVE))
            customMessages.send(guild, CustomMessageEvent.MEMBER_LEAVE, customMessages.leaveValues(guild, event.getUser(), event.getMember()));
        TextChannel tc = vortex.getDatabase().settings.getSettings(guild).getServerLogChannel(guild);
        if(tc==null)
            return;
        OffsetDateTime now = OffsetDateTime.now();
        Localizer t = vortex.localizer(guild);
        String msg = t.text("basiclog.left", FormatUtil.formatFullUser(event.getUser()));
        Member member = event.getMember();
        if(member != null)
        {
            long seconds = member.getTimeJoined().until(now, ChronoUnit.SECONDS);
            String roles = member.getRoles().isEmpty() ? "" 
                    : t.text("basiclog.leftRoles", "`"+member.getRoles().stream().map(role -> role.getName()).collect(Collectors.joining("`, `"))+"`");
            msg += t.text("basiclog.leftJoined", member.getTimeJoined().format(DateTimeFormatter.RFC_1123_DATE_TIME), 
                    FormatUtil.secondsToTimeCompact(seconds)) + roles;
        }
        log(now, tc, LEAVE, msg, null);
    }
    
    
    // Voice Logs
    
    public void logVoiceUpdate(GuildVoiceUpdateEvent event)
    {
        sendVoiceUpdate(event);
        TextChannel tc = vortex.getDatabase().settings.getSettings(event.getGuild()).getVoiceLogChannel(event.getGuild());
        if(tc==null)
            return;
        Localizer t = vortex.localizer(event.getGuild());
        String user = FormatUtil.formatFullUser(event.getMember().getUser());
        AudioChannel left = event.getChannelLeft();
        AudioChannel joined = event.getChannelJoined();
        if(left==null)
            log(OffsetDateTime.now(), tc, Emoji.VOICE_JOIN, t.text("basiclog.voiceJoined", user, joined.getName()), null);
        else if(joined==null)
            log(OffsetDateTime.now(), tc, Emoji.VOICE_LEAVE, t.text("basiclog.voiceLeft", user, left.getName()), null);
        else
            log(OffsetDateTime.now(), tc, Emoji.VOICE_CHANGE, t.text("basiclog.voiceMoved", user, left.getName(), joined.getName()), null);
    }
    
    private void sendVoiceUpdate(GuildVoiceUpdateEvent event)
    {
        Guild guild = event.getGuild();
        AudioChannel left = event.getChannelLeft();
        AudioChannel joined = event.getChannelJoined();
        CustomMessageEvent voiceEvent = left==null ? CustomMessageEvent.VOICE_JOIN 
                : joined==null ? CustomMessageEvent.VOICE_LEAVE : CustomMessageEvent.VOICE_MOVE;
        if(!customMessages.hasMessages(guild, voiceEvent))
            return;
        TemplateValues values = customMessages.userValues(guild, event.getMember().getUser());
        if(voiceEvent==CustomMessageEvent.VOICE_MOVE)
            values.put(TemplateVariable.BEFORE, left.getAsMention()).put(TemplateVariable.AFTER, joined.getAsMention());
        else
            values.put(TemplateVariable.CHANNEL, (left==null ? joined : left).getAsMention());
        customMessages.send(guild, voiceEvent, values);
    }
    
    
    // Avatar Logs
    
    public void logAvatarChange(UserUpdateAvatarEvent event)
    {
        List<TextChannel> logs = event.getUser().getMutualGuilds().stream()
            .map(guild -> vortex.getDatabase().settings.getSettings(guild).getAvatarLogChannel(guild))
            .filter(tc -> tc!=null)
            .collect(Collectors.toList());
        List<Guild> customMessageGuilds = event.getUser().getMutualGuilds().stream()
            .filter(guild -> customMessages.hasMessages(guild, CustomMessageEvent.AVATAR_CHANGE))
            .collect(Collectors.toList());
        if(logs.isEmpty() && customMessageGuilds.isEmpty())
            return;
        OffsetDateTime now = OffsetDateTime.now();
        vortex.getThreadpool().execute(() -> 
        {
            byte[] im = avatarSaver.makeAvatarImage(event.getUser(), event.getOldAvatarUrl(ImageFormat.PNG), event.getOldAvatarId());
            if(im==null)
                return;
            logs.forEach(tc -> logFile(now, tc, AVATAR, vortex.localizer(tc.getGuild()).text("basiclog.avatarChanged", 
                    FormatUtil.formatFullUser(event.getUser()), 
                    event.getUser().getAvatarId()!=null && event.getUser().getAvatarId().startsWith("a_") ? " " + Emoji.GIF_AVATAR : ""), 
                    im, AVATAR_CHANGE_FILE));
            customMessageGuilds.forEach(guild -> customMessages.send(guild, CustomMessageEvent.AVATAR_CHANGE, 
                    customMessages.userValues(guild, event.getUser()), 
                    action -> action.addFiles(FileUpload.fromData(im, AVATAR_CHANGE_FILE))));
        });
    }
}
