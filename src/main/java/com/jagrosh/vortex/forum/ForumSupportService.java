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
package com.jagrosh.vortex.forum;

import com.jagrosh.vortex.config.GuildConfigService;
import com.jagrosh.vortex.config.InvalidSettingException;
import com.jagrosh.vortex.config.NotifyChannels;
import com.jagrosh.vortex.database.managers.ForumSupportManager;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.concrete.ForumChannel;

/**
 * フォーラムの対応管理の設定の検証と保存。検証に通らない値は {@link InvalidSettingException} で断り、何も保存しない。
 */
public class ForumSupportService
{
    // 投稿のタグを変え（運営だけが付けられるタグには「スレッドの管理」が要る）、操作ボタンを送り、最後の発言を読むのに要る権限
    private final static Permission[] FORUM_PERMISSIONS = {Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND_IN_THREADS, 
            Permission.MANAGE_THREADS, Permission.MESSAGE_EMBED_LINKS, Permission.MESSAGE_HISTORY};
    
    private final ForumSupportManager manager;
    
    public ForumSupportService(ForumSupportManager manager)
    {
        this.manager = manager;
    }
    
    /**
     * @return サーバーにある全部のフォーラムの設定。まだ設定していないフォーラムは無効として入る
     */
    public List<ForumSupport> supports(Guild guild)
    {
        return guild.getForumChannels().stream().map(this::support).collect(Collectors.toList());
    }
    
    public ForumSupport support(ForumChannel forum)
    {
        ForumSupport saved = manager.getSupports(forum.getGuild()).get(forum.getIdLong());
        return saved == null ? ForumSupport.unset(forum.getIdLong()) : withoutDeleted(saved, forum);
    }
    
    /**
     * @return 保存したあとにDiscordで削除された、ロール・チャンネル・タグを除いた設定
     */
    private static ForumSupport withoutDeleted(ForumSupport saved, ForumChannel forum)
    {
        Guild guild = forum.getGuild();
        ForumFlow flow = saved.flow();
        boolean hasNotifyChannel = guild.getTextChannelById(saved.notifications().channelId()) != null;
        return new ForumSupport(saved.forumId(), saved.enabled(), 
                saved.staffRoleIds().stream().filter(roleId -> guild.getRoleById(roleId) != null).collect(Collectors.toList()),
                hasNotifyChannel ? saved.notifications() : ForumNotifications.NONE,
                saved.statuses().stream().filter(status -> forum.getAvailableTagById(status.tagId()) != null).collect(Collectors.toList()),
                new ForumFlow(existingTag(forum, flow.openedTagId()), existingTag(forum, flow.staffRepliedTagId()), 
                        existingTag(forum, flow.resolvedTagId()), flow.inactiveDays(), flow.reopens()), 
                withoutDeletedTags(saved.questionnaire(), forum));
    }
    
    private static ForumQuestionnaire withoutDeletedTags(ForumQuestionnaire saved, ForumChannel forum)
    {
        return saved.withQuestions(saved.questions().stream()
                .map(question -> question.withTags(question.tagIds().entrySet().stream()
                        .filter(tag -> forum.getAvailableTagById(tag.getValue()) != null)
                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue))))
                .collect(Collectors.toList()));
    }
    
    private static long existingTag(ForumChannel forum, long tagId)
    {
        return forum.getAvailableTagById(tagId) == null ? ForumSupport.NO_STATUS : tagId;
    }
    
    /**
     * 渡されたフォーラムの設定を保存する。渡されなかったフォーラムの設定は変えない。
     *
     * @param editor 設定を変えている人。この人に見えないフォーラムとチャンネルは選べない
     */
    public void replaceSupports(Guild guild, Member editor, List<ForumSupport> supports)
    {
        // 変えていないフォーラムは、検査をやり直さない（Botの権限が足りなくなったフォーラムがあると、ほかのフォーラムの設定まで保存できなくなる）
        List<ForumSupport> changed = supports.stream()
                .filter(support -> !support.equals(support(requireForum(guild, editor, support.forumId()))))
                .collect(Collectors.toList());
        changed.forEach(support -> validate(guild, editor, support));
        changed.forEach(support -> manager.setSupport(guild, support));
    }
    
    private static ForumChannel requireForum(Guild guild, Member editor, long forumId)
    {
        ForumChannel forum = guild.getForumChannelById(forumId);
        if(forum == null || !editor.hasPermission(forum, Permission.VIEW_CHANNEL))
            throw new InvalidSettingException("forumMissing");
        return forum;
    }
    
    private void validate(Guild guild, Member editor, ForumSupport support)
    {
        ForumChannel forum = requireForum(guild, editor, support.forumId());
        validateStatuses(forum, support);
        validateFlow(forum, support);
        validateQuestionnaire(forum, support.questionnaire());
        validateAnswerTags(forum, support);
        if(support.staffRoleIds().size() > GuildConfigService.MAX_SELECTED)
            throw new InvalidSettingException("tooManySelected", GuildConfigService.MAX_SELECTED);
        if(support.staffRoleIds().stream().anyMatch(roleId -> guild.getRoleById(roleId) == null))
            throw new InvalidSettingException("entityMissing");
        // 全員が持つロールは Member.getRoles に入らないので、選んでも誰も操作できない
        if(support.staffRoleIds().contains(guild.getPublicRole().getIdLong()))
            throw new InvalidSettingException("forumEveryoneRole");
        validateDigest(forum, support.notifications());
        long notifyChannelId = support.notifications().channelId();
        if(notifyChannelId != ForumNotifications.NO_CHANNEL && notifyChannelId != support(forum).notifications().channelId())
            NotifyChannels.requireUsable(guild, editor, notifyChannelId);
        if(support.enabled())
            requireReady(forum, support);
    }
    
    private static void validateStatuses(ForumChannel forum, ForumSupport support)
    {
        List<ForumStatus> statuses = support.statuses();
        if(statuses.stream().anyMatch(status -> forum.getAvailableTagById(status.tagId()) == null))
            throw new InvalidSettingException("forumTagMissing", forum.getName());
        if(statuses.stream().map(ForumStatus::tagId).distinct().count() < statuses.size())
            throw new InvalidSettingException("forumStatusDuplicate", forum.getName());
    }
    
    private static void validateFlow(ForumChannel forum, ForumSupport support)
    {
        ForumFlow flow = support.flow();
        if(flow.inactiveDays() < 0 || flow.inactiveDays() > ForumFlow.MAX_INACTIVE_DAYS)
            throw new InvalidSettingException("forumInactiveDays", ForumFlow.MAX_INACTIVE_DAYS);
        boolean usesOtherTag = LongStream.of(flow.openedTagId(), flow.staffRepliedTagId(), flow.resolvedTagId())
                .anyMatch(tagId -> tagId != ForumSupport.NO_STATUS && support.status(tagId) == null);
        if(usesOtherTag)
            throw new InvalidSettingException("forumFlowStatus", forum.getName());
    }
    
    private static void validateQuestionnaire(ForumChannel forum, ForumQuestionnaire questionnaire)
    {
        if(questionnaire.title().length() > ForumQuestionnaire.MAX_TITLE_LENGTH)
            throw new InvalidSettingException("forumQuestionnaireTitle", ForumQuestionnaire.MAX_TITLE_LENGTH);
        List<ForumQuestion> questions = questionnaire.questions();
        if(questions.size() > ForumQuestionnaire.MAX_QUESTIONS)
            throw new InvalidSettingException("forumTooManyQuestions", ForumQuestionnaire.MAX_QUESTIONS);
        if(questions.stream().map(ForumQuestion::label).distinct().count() < questions.size())
            throw new InvalidSettingException("forumQuestionDuplicate", forum.getName());
        questions.forEach(ForumSupportService::validateQuestion);
    }
    
    private static void validateQuestion(ForumQuestion question)
    {
        if(question.label().isEmpty() || question.label().length() > ForumQuestion.MAX_LABEL_LENGTH)
            throw new InvalidSettingException("forumQuestionLabel", ForumQuestion.MAX_LABEL_LENGTH);
        List<String> options = question.options();
        if(options.size() > ForumQuestion.MAX_OPTIONS || options.stream().anyMatch(option -> option.length() > ForumQuestion.MAX_OPTION_LENGTH))
            throw new InvalidSettingException("forumQuestionOptions", question.label(), ForumQuestion.MAX_OPTIONS, ForumQuestion.MAX_OPTION_LENGTH);
        if(options.stream().distinct().count() < options.size())
            throw new InvalidSettingException("forumOptionDuplicate", question.label());
    }
    
    private static void validateAnswerTags(ForumChannel forum, ForumSupport support)
    {
        Set<Long> tagIds = support.questionnaire().answerTagIds();
        if(tagIds.stream().anyMatch(tagId -> forum.getAvailableTagById(tagId) == null))
            throw new InvalidSettingException("forumTagMissing", forum.getName());
        // ステータスのタグを回答で付けると、ステータスを手で変えたものとして扱われる
        if(tagIds.stream().anyMatch(tagId -> support.status(tagId) != null))
            throw new InvalidSettingException("forumAnswerTagIsStatus", forum.getName());
    }
    
    private static void validateDigest(ForumChannel forum, ForumNotifications notifications)
    {
        if(!notifications.sendsDigest())
            return;
        if(notifications.digestHour() < 0 || notifications.digestHour() > ForumNotifications.MAX_HOUR)
            throw new InvalidSettingException("forumDigestHour", ForumNotifications.MAX_HOUR);
        if(notifications.channelId() == ForumNotifications.NO_CHANNEL)
            throw new InvalidSettingException("forumDigestChannel", forum.getName());
    }
    
    /**
     * 有効にしても動かない設定を断る。無効のあいだは、途中まで入力した設定も保存できる。
     */
    private static void requireReady(ForumChannel forum, ForumSupport support)
    {
        if(support.statuses().isEmpty())
            throw new InvalidSettingException("forumNoStatuses", forum.getName());
        if(support.staffRoleIds().isEmpty())
            throw new InvalidSettingException("forumNoStaffRoles", forum.getName());
        ForumFlow flow = support.flow();
        boolean canResolveAndReopen = flow.staffRepliedTagId() != ForumSupport.NO_STATUS && flow.resolvedTagId() != ForumSupport.NO_STATUS 
                && flow.staffRepliedTagId() != flow.resolvedTagId();
        if((flow.inactiveDays() > 0 || flow.reopens()) && !canResolveAndReopen)
            throw new InvalidSettingException("forumResolveStatuses", forum.getName());
        if(!forum.getGuild().getSelfMember().hasPermission(forum, FORUM_PERMISSIONS))
            throw new InvalidSettingException("forumPermissions", forum.getName());
    }
}
