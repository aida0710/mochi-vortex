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
package com.jagrosh.vortex.custommessage;

import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.utils.FormatUtil;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message.MentionType;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.exceptions.PermissionException;
import net.dv8tion.jda.api.requests.restaction.MessageCreateAction;
import net.dv8tion.jda.api.utils.MarkdownSanitizer;
import net.dv8tion.jda.api.utils.messages.MessageRequest;

/**
 * イベントに登録されたカスタムメッセージを、登録の数だけ送る。
 */
public class CustomMessageSender
{
    private final static DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private final static DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private final static DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    
    private final Vortex vortex;
    
    public CustomMessageSender(Vortex vortex)
    {
        this.vortex = vortex;
    }
    
    /**
     * @return このイベントに、チャンネルへ送るメッセージが登録されていればtrue。値や添付を組み立てる前に確かめる
     */
    public boolean hasMessages(Guild guild, CustomMessageEvent event)
    {
        return !messagesOf(guild, event).isEmpty();
    }
    
    private List<CustomMessage> messagesOf(Guild guild, CustomMessageEvent event)
    {
        return vortex.getDatabase().customMessages.getMessages(guild).stream()
                .filter(message -> message.event() == event && !message.directMessage())
                .collect(Collectors.toList());
    }
    
    public void send(Guild guild, CustomMessageEvent event, TemplateValues values)
    {
        send(guild, event, values, UnaryOperator.identity());
    }
    
    /**
     * @param attachment 埋め込みやファイルを付ける処理。送信先ごとに呼ぶ
     */
    public void send(Guild guild, CustomMessageEvent event, TemplateValues values, UnaryOperator<MessageCreateAction> attachment)
    {
        for(CustomMessage message: messagesOf(guild, event))
        {
            TextChannel channel = guild.getTextChannelById(message.channelId());
            if(channel == null)
                continue;
            try
            {
                MessageCreateAction action = attachment.apply(channel.sendMessage(message.template().render(values)));
                allowMentions(action, message.template(), values);
                action.queue();
            }
            catch(PermissionException ignore) {} // 保存した後に、送信先の権限が外された
        }
    }
    
    /**
     * 参加した本人に、DMで送るメッセージを送る。DMを受け取らない設定の人には届かない。
     */
    public void sendJoinDirectMessages(Guild guild, User user)
    {
        List<CustomMessage> messages = vortex.getDatabase().customMessages.getMessages(guild).stream()
                .filter(message -> message.event() == CustomMessageEvent.MEMBER_JOIN && message.directMessage())
                .collect(Collectors.toList());
        if(messages.isEmpty() || user.isBot())
            return;
        TemplateValues values = joinValues(guild, user);
        user.openPrivateChannel().queue(channel -> messages.forEach(message -> 
                channel.sendMessage(message.template().render(values)).queue(sent -> {}, failure -> {})), failure -> {});
    }
    
    /**
     * 通知する相手を、文面に書かれたメンションだけに限る。
     */
    public static void allowMentions(MessageRequest<?> request, MessageTemplate template, TemplateValues values)
    {
        request.setAllowedMentions(template.mentionsEveryone() ? EnumSet.of(MentionType.EVERYONE, MentionType.HERE) : Set.of());
        request.mentionRoles(toArray(template.mentionedRoleIds()));
        request.mentionUsers(toArray(template.mentionedUserIds(values)));
    }
    
    private static long[] toArray(Set<Long> ids)
    {
        return ids.stream().mapToLong(Long::longValue).toArray();
    }
    
    // ---- 変数の値の組み立て
    
    /**
     * @return どのイベントでも使える変数の値
     */
    public TemplateValues commonValues(Guild guild)
    {
        ZonedDateTime now = ZonedDateTime.now(timezone(guild));
        return new TemplateValues(vortex.localizer(guild).text("custommessage.unknown"))
                .putName(TemplateVariable.SERVER, guild.getName())
                .put(TemplateVariable.MEMBER_COUNT, guild.getMemberCount())
                .put(TemplateVariable.DATE, now.format(DATE))
                .put(TemplateVariable.TIME, now.format(TIME));
    }
    
    /**
     * @return どのイベントでも使える変数と、ユーザーの変数の値
     */
    public TemplateValues userValues(Guild guild, User user)
    {
        Member member = guild.getMember(user);
        return commonValues(guild)
                .putName(TemplateVariable.USER, user.getName())
                .putName(TemplateVariable.DISPLAY_NAME, member == null ? user.getEffectiveName() : member.getEffectiveName())
                .put(TemplateVariable.USER_ID, user.getId())
                .put(TemplateVariable.MENTION, user.getAsMention());
    }
    
    /**
     * @param username 送信したときのユーザー名。送信者がもうどのサーバーにもおらず、ユーザーの情報を取れないときに使う
     */
    public TemplateValues formerUserValues(Guild guild, long userId, String username)
    {
        return commonValues(guild)
                .putName(TemplateVariable.USER, username)
                .putName(TemplateVariable.DISPLAY_NAME, username)
                .put(TemplateVariable.USER_ID, userId)
                .put(TemplateVariable.MENTION, User.fromId(userId).getAsMention());
    }
    
    public TemplateValues joinValues(Guild guild, User user)
    {
        return userValues(guild, user)
                .put(TemplateVariable.CREATED, dateTime(guild, user.getTimeCreated()))
                .put(TemplateVariable.ACCOUNT_AGE, elapsed(guild, user.getTimeCreated()));
    }
    
    /**
     * @param member 退出したメンバー。Botのメモリに残っていなければnull（参加日時などは「不明」になる）
     */
    public TemplateValues leaveValues(Guild guild, User user, Member member)
    {
        TemplateValues values = joinValues(guild, user);
        if(member == null)
            return values;
        String roles = member.getRoles().stream().map(Role::getName).collect(Collectors.joining(", "));
        return values
                .putName(TemplateVariable.DISPLAY_NAME, member.getEffectiveName())
                .put(TemplateVariable.JOINED, dateTime(guild, member.getTimeJoined()))
                .put(TemplateVariable.STAY, elapsed(guild, member.getTimeJoined()))
                .putName(TemplateVariable.ROLES, roles.isEmpty() ? vortex.localizer(guild).text("display.none") : roles);
    }
    
    private ZoneId timezone(Guild guild)
    {
        return vortex.getDatabase().settings.getSettings(guild).getTimezone();
    }
    
    private String dateTime(Guild guild, OffsetDateTime time)
    {
        return time.atZoneSameInstant(timezone(guild)).format(DATE_TIME);
    }
    
    private String elapsed(Guild guild, OffsetDateTime since)
    {
        Localizer t = vortex.localizer(guild);
        // 文面の側で太字などを付けられるよう、期間の表記に付いている太字は外す
        return MarkdownSanitizer.sanitize(FormatUtil.secondsToTime(since.until(OffsetDateTime.now(), ChronoUnit.SECONDS), t));
    }
}
