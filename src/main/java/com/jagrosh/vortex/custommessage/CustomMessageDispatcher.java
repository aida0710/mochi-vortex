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
package com.jagrosh.vortex.custommessage;

import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.automod.RedirectChain;
import com.jagrosh.vortex.database.managers.GuildToggleManager.GuildToggle;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.logging.MessageCache.CachedMessage;
import com.jagrosh.vortex.utils.FormatUtil;
import com.jagrosh.vortex.utils.LogUtil;
import com.typesafe.config.Config;
import java.awt.Color;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.IMentionable;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.PermissionOverride;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.channel.middleman.AudioChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildMessageChannel;
import net.dv8tion.jda.api.events.guild.member.GuildMemberJoinEvent;
import net.dv8tion.jda.api.events.guild.member.GuildMemberRemoveEvent;
import net.dv8tion.jda.api.events.guild.voice.GuildVoiceUpdateEvent;
import net.dv8tion.jda.api.events.user.update.UserUpdateAvatarEvent;
import net.dv8tion.jda.api.events.user.update.UserUpdateGlobalNameEvent;
import net.dv8tion.jda.api.events.user.update.UserUpdateNameEvent;
import net.dv8tion.jda.api.utils.FileUpload;
import net.dv8tion.jda.api.utils.ImageFormat;

/**
 * Discordのイベントから変数の値と添付（埋め込み・ファイル）を組み立て、そのイベントに登録されたカスタムメッセージを送る。
 *
 * @author John Grosh (john.a.grosh@gmail.com)
 */
public class CustomMessageDispatcher
{
    // 転送先を何段たどっても、埋め込みの説明の上限（4,096字）に収まる長さ
    private final static int MAX_SHOWN_URL_LENGTH = 300;
    private final static String REDIR_MID = "\uD83D\uDD39"; // 🔹
    private final static String REDIR_END = "\uD83D\uDD37"; // 🔷
    
    // 編集の埋め込みの説明欄に「編集前」と「編集後」を並べられる長さ。超えたら「編集後」をフィールドへ分ける
    private final static int EDIT_DESCRIPTION_LIMIT = 2048;
    
    private final static String DELETED_MESSAGES_FILE = "DeletedMessages.txt";
    private final static String AVATAR_CHANGE_FILE = "AvatarChange.png";
    
    private final Vortex vortex;
    private final AvatarSaver avatarSaver;
    private final CustomMessageSender customMessages;
    
    public CustomMessageDispatcher(Vortex vortex, Config config)
    {
        this.vortex = vortex;
        this.avatarSaver = new AvatarSaver(config);
        this.customMessages = new CustomMessageSender(vortex);
    }
    
    /**
     * サーバーの管理者は、チャンネルでBotの「メッセージ履歴を読む」を拒否すると、そのチャンネルのメッセージの編集・削除を、カスタムメッセージで送らないようにできる。
     * スレッドとフォーラムの投稿は自分の権限設定を持たないので、親チャンネルの設定を見る。
     */
    private static boolean isMessageLogDisabled(GuildMessageChannel channel)
    {
        PermissionOverride override = channel.getPermissionContainer().getPermissionOverride(channel.getGuild().getSelfMember());
        return override!=null && override.getDenied().contains(Permission.MESSAGE_HISTORY);
    }
    
    // ---- メッセージ
    
    public void sendMessageEdit(Message newMessage, CachedMessage oldMessage)
    {
        if(oldMessage==null)
            return;
        GuildMessageChannel source = newMessage.getGuildChannel();
        if(isMessageLogDisabled(source))
            return;
        Guild guild = newMessage.getGuild();
        if(!customMessages.hasMessages(guild, CustomMessageEvent.MESSAGE_EDIT))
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
        customMessages.send(guild, CustomMessageEvent.MESSAGE_EDIT, 
                customMessages.userValues(guild, newMessage.getAuthor()).put(TemplateVariable.CHANNEL, source.getAsMention()), 
                action -> action.setEmbeds(embed));
    }
    
    public void sendMessageDelete(CachedMessage oldMessage)
    {
        if(oldMessage==null)
            return;
        Guild guild = oldMessage.getGuild(vortex.getShardManager());
        if(guild==null)
            return;
        GuildMessageChannel source = oldMessage.getChannel(guild);
        if(source==null || isMessageLogDisabled(source))
            return;
        sendSingleDelete(source, oldMessage);
    }
    
    private void sendSingleDelete(GuildMessageChannel source, CachedMessage deleted)
    {
        Guild guild = source.getGuild();
        if(!customMessages.hasMessages(guild, CustomMessageEvent.MESSAGE_DELETE))
            return;
        String formatted = FormatUtil.formatMessage(deleted);
        if(formatted.isEmpty())
            return;
        MessageEmbed embed = new EmbedBuilder()
                .setColor(Color.RED)
                .appendDescription(formatted)
                .build();
        User author = deleted.getAuthor(vortex.getShardManager());
        TemplateValues values = author==null 
                ? customMessages.formerUserValues(guild, deleted.getAuthorId(), deleted.getUsername()) 
                : customMessages.userValues(guild, author);
        customMessages.send(guild, CustomMessageEvent.MESSAGE_DELETE, values.put(TemplateVariable.CHANNEL, source.getAsMention()), 
                action -> action.setEmbeds(embed));
    }
    
    public void sendBulkDelete(List<CachedMessage> messages, int count, GuildMessageChannel source)
    {
        if(count==0 || messages.isEmpty())
            return;
        if(isMessageLogDisabled(source))
            return;
        if(messages.size()==1)
        {
            sendSingleDelete(source, messages.get(0));
            return;
        }
        Guild guild = source.getGuild();
        if(!customMessages.hasMessages(guild, CustomMessageEvent.MESSAGE_BULK_DELETE))
            return;
        Localizer t = vortex.localizer(guild);
        byte[] deletedText = LogUtil.logCachedMessagesForwards(t.text("basiclog.deletedMessagesTitle"), messages, vortex.getShardManager()).getBytes(StandardCharsets.UTF_8);
        customMessages.send(guild, CustomMessageEvent.MESSAGE_BULK_DELETE, 
                customMessages.commonValues(guild)
                        .put(TemplateVariable.CHANNEL, source.getAsMention())
                        .put(TemplateVariable.COUNT, count)
                        .put(TemplateVariable.LOGGED_COUNT, messages.size()), 
                action -> action.addFiles(FileUpload.fromData(deletedText, DELETED_MESSAGES_FILE)));
    }
    
    /**
     * @param channel リンクが書かれたチャンネル
     */
    public void sendLinkRedirect(Member sender, IMentionable channel, RedirectChain chain)
    {
        Guild guild = sender.getGuild();
        if(!customMessages.hasMessages(guild, CustomMessageEvent.LINK_REDIRECT))
            return;
        List<String> redirects = chain.redirects();
        StringBuilder sb = new StringBuilder(REDIR_END+" **"+shortened(chain.link())+"**");
        for(int i=0; i<redirects.size(); i++)
            sb.append("\n").append(redirects.size()-1==i ? REDIR_END + " **" : REDIR_MID).append(shortened(redirects.get(i))).append(redirects.size()-1==i ? "**" : "");
        MessageEmbed embed = new EmbedBuilder().setColor(Color.BLUE.brighter().brighter()).appendDescription(sb.toString()).build();
        customMessages.send(guild, CustomMessageEvent.LINK_REDIRECT, 
                customMessages.userValues(guild, sender.getUser()).put(TemplateVariable.CHANNEL, channel.getAsMention()), 
                action -> action.setEmbeds(embed));
    }
    
    private static String shortened(String url)
    {
        return url.length() <= MAX_SHOWN_URL_LENGTH ? url : url.substring(0, MAX_SHOWN_URL_LENGTH) + "…";
    }
    
    
    // ---- メンバー
    
    public void sendNameChange(UserUpdateNameEvent event)
    {
        sendNameChangeInMutualGuilds(event.getUser(), CustomMessageEvent.NAME_CHANGE, event.getOldName(), event.getNewName());
    }
    
    public void sendDisplayNameChange(UserUpdateGlobalNameEvent event)
    {
        sendNameChangeInMutualGuilds(event.getUser(), CustomMessageEvent.DISPLAY_NAME_CHANGE, event.getOldGlobalName(), event.getNewGlobalName());
    }
    
    /**
     * そのユーザーがいるサーバーすべてで、名前の変更に登録されたカスタムメッセージを送る。
     *
     * @param before 変更前の名前。設定されていなかったならnull
     * @param after  変更後の名前。設定を外したならnull
     */
    private void sendNameChangeInMutualGuilds(User user, CustomMessageEvent nameEvent, String before, String after)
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
    
    public void sendLeaveMessages(GuildMemberRemoveEvent event)
    {
        Guild guild = event.getGuild();
        if(customMessages.hasMessages(guild, CustomMessageEvent.MEMBER_LEAVE))
            customMessages.send(guild, CustomMessageEvent.MEMBER_LEAVE, customMessages.leaveValues(guild, event.getUser(), event.getMember()));
    }
    
    
    // ---- ボイスチャンネル
    
    public void sendVoiceUpdate(GuildVoiceUpdateEvent event)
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
    
    
    // ---- アバター
    
    public void sendAvatarChange(UserUpdateAvatarEvent event)
    {
        List<Guild> guilds = event.getUser().getMutualGuilds().stream()
            .filter(guild -> customMessages.hasMessages(guild, CustomMessageEvent.AVATAR_CHANGE))
            .collect(Collectors.toList());
        if(guilds.isEmpty())
            return;
        vortex.getThreadpool().execute(() -> 
        {
            byte[] im = avatarSaver.makeAvatarImage(event.getUser(), event.getOldAvatarUrl(ImageFormat.PNG), event.getOldAvatarId());
            if(im==null)
                return;
            guilds.forEach(guild -> customMessages.send(guild, CustomMessageEvent.AVATAR_CHANGE, 
                    customMessages.userValues(guild, event.getUser()), 
                    action -> action.addFiles(FileUpload.fromData(im, AVATAR_CHANGE_FILE))));
        });
    }
}
