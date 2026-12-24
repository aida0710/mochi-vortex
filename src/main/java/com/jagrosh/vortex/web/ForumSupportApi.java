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

import com.jagrosh.vortex.config.InvalidSettingException;
import com.jagrosh.vortex.forum.ForumButtonStyle;
import com.jagrosh.vortex.forum.ForumFlow;
import com.jagrosh.vortex.forum.ForumNotifications;
import com.jagrosh.vortex.forum.ForumQuestion;
import com.jagrosh.vortex.forum.ForumQuestionnaire;
import com.jagrosh.vortex.forum.ForumStatus;
import com.jagrosh.vortex.forum.ForumSupport;
import com.jagrosh.vortex.forum.ForumSupportService;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.concrete.ForumChannel;

/**
 * フォーラムの対応管理の設定を、Webの設定画面と受け渡す形へ変換する。
 */
public class ForumSupportApi
{
    private final ForumSupportService service;
    
    public ForumSupportApi(ForumSupportService service)
    {
        this.service = service;
    }
    
    public record ForumTagOption(String id, String name) {}
    
    public record ForumOption(String id, String name, List<ForumTagOption> tags) {}
    
    /**
     * @param buttonStyle ボタンの色の名前（ForumButtonStyle の key）
     */
    public record ForumStatusConfig(String tagId, String buttonStyle, boolean requiresReason, boolean notifies, boolean closes) {}
    
    /**
     * @param options 選択肢。空なら、文字の入力で回答してもらう
     * @param tagIds  選択肢から、回答に選ばれたときに付けるタグへの対応。タグを付けない選択肢は入っていない
     */
    public record ForumQuestionConfig(String label, List<String> options, Map<String,String> tagIds) {}
    
    /**
     * @param notifyChannelId    知らせないならnull
     * @param digestHour         返信待ちの投稿の一覧を送る時刻（0〜23時）。送らないならnull
     * @param openedTagId        ステータスを変えないならnull。staffRepliedTagId と resolvedTagId も同じ
     * @param questionnaireTitle 質問のメッセージの見出し。空なら標準の見出しを使う
     */
    public record ForumSupportConfig(String forumId, boolean enabled, List<String> staffRoleIds, String notifyChannelId, Integer digestHour, 
            List<ForumStatusConfig> statuses, String openedTagId, String staffRepliedTagId, String resolvedTagId, int inactiveDays, boolean reopens, 
            String questionnaireTitle, List<ForumQuestionConfig> questions) {}
    
    /**
     * @param viewer 設定を見ている利用者。この人が見られるフォーラムだけを返す
     */
    public static List<ForumOption> forums(Guild guild, Member viewer)
    {
        return visibleForums(guild, viewer).stream()
                .map(forum -> new ForumOption(forum.getId(), forum.getName(), 
                        forum.getAvailableTags().stream().map(tag -> new ForumTagOption(tag.getId(), tag.getName())).collect(Collectors.toList())))
                .collect(Collectors.toList());
    }
    
    /**
     * @return {@link #forums} と同じ並びの設定。まだ設定していないフォーラムも入る
     */
    public List<ForumSupportConfig> read(Guild guild, Member viewer)
    {
        return visibleForums(guild, viewer).stream().map(forum -> toConfig(service.support(forum))).collect(Collectors.toList());
    }
    
    private static List<ForumChannel> visibleForums(Guild guild, Member viewer)
    {
        return guild.getForumChannels().stream().filter(forum -> viewer.hasPermission(forum, Permission.VIEW_CHANNEL)).collect(Collectors.toList());
    }
    
    private static ForumSupportConfig toConfig(ForumSupport support)
    {
        ForumFlow flow = support.flow();
        ForumNotifications notifications = support.notifications();
        return new ForumSupportConfig(Long.toUnsignedString(support.forumId()), support.enabled(), 
                support.staffRoleIds().stream().map(Long::toUnsignedString).collect(Collectors.toList()), 
                EntityIds.format(notifications.channelId(), ForumNotifications.NO_CHANNEL), 
                notifications.sendsDigest() ? notifications.digestHour() : null, 
                support.statuses().stream().map(status -> new ForumStatusConfig(Long.toUnsignedString(status.tagId()), status.buttonStyle().key, 
                        status.requiresReason(), status.notifies(), status.closes())).collect(Collectors.toList()), 
                EntityIds.format(flow.openedTagId(), ForumSupport.NO_STATUS), EntityIds.format(flow.staffRepliedTagId(), ForumSupport.NO_STATUS), 
                EntityIds.format(flow.resolvedTagId(), ForumSupport.NO_STATUS), flow.inactiveDays(), flow.reopens(), 
                support.questionnaire().title(), 
                support.questionnaire().questions().stream().map(ForumSupportApi::toQuestionConfig).collect(Collectors.toList()));
    }
    
    private static ForumQuestionConfig toQuestionConfig(ForumQuestion question)
    {
        return new ForumQuestionConfig(question.label(), question.options(), question.tagIds().entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, tag -> Long.toUnsignedString(tag.getValue()))));
    }
    
    /**
     * @param configs 変えるフォーラムの設定。入っていないフォーラムは変えない
     */
    public void write(Guild guild, Member editor, List<ForumSupportConfig> configs)
    {
        service.replaceSupports(guild, editor, configs.stream().map(ForumSupportApi::parse).collect(Collectors.toList()));
    }
    
    private static ForumSupport parse(ForumSupportConfig config)
    {
        ForumFlow flow = new ForumFlow(EntityIds.parse(config.openedTagId(), ForumSupport.NO_STATUS), EntityIds.parse(config.staffRepliedTagId(), ForumSupport.NO_STATUS), 
                EntityIds.parse(config.resolvedTagId(), ForumSupport.NO_STATUS), config.inactiveDays(), config.reopens());
        List<ForumQuestion> questions = config.questions().stream().map(ForumSupportApi::parseQuestion).collect(Collectors.toList());
        ForumNotifications notifications = new ForumNotifications(EntityIds.parse(config.notifyChannelId(), ForumNotifications.NO_CHANNEL), 
                config.digestHour() == null ? ForumNotifications.NO_DIGEST : config.digestHour());
        return new ForumSupport(EntityIds.require(config.forumId()), config.enabled(), 
                config.staffRoleIds().stream().map(EntityIds::require).collect(Collectors.toList()), 
                notifications, 
                config.statuses().stream().map(ForumSupportApi::parseStatus).collect(Collectors.toList()), flow, 
                new ForumQuestionnaire(config.questionnaireTitle().trim(), questions));
    }
    
    private static ForumQuestion parseQuestion(ForumQuestionConfig question)
    {
        return ForumQuestion.ofInput(question.label(), question.options()).withTags(question.tagIds().entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, tag -> EntityIds.require(tag.getValue()))));
    }
    
    private static ForumStatus parseStatus(ForumStatusConfig status)
    {
        ForumButtonStyle style = ForumButtonStyle.ofKey(status.buttonStyle());
        if(style == null)
            throw new InvalidSettingException("unknownButtonStyle", status.buttonStyle());
        return new ForumStatus(EntityIds.require(status.tagId()), style, status.requiresReason(), status.notifies(), status.closes());
    }
}
