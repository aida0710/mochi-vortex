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

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.attribute.IPostContainer;

/**
 * フォーラム1つ分の、投稿の対応を管理する設定。
 *
 * @param staffRoleIds 対応するロール。ボタンを操作でき、返信が運営の返信として扱われる
 * @param statuses     ステータスとして使うタグ。ボタンの並び順
 */
public record ForumSupport(long forumId, boolean enabled, List<Long> staffRoleIds, ForumNotifications notifications, 
        List<ForumStatus> statuses, ForumFlow flow, ForumQuestionnaire questionnaire)
{
    public final static long NO_STATUS = 0;
    
    /**
     * @return まだ設定していないフォーラムの設定
     */
    public static ForumSupport unset(long forumId)
    {
        return new ForumSupport(forumId, false, List.of(), ForumNotifications.NONE, List.of(), ForumFlow.MANUAL, ForumQuestionnaire.NONE);
    }
    
    public ForumSupport withEnabled(boolean newEnabled)
    {
        return new ForumSupport(forumId, newEnabled, staffRoleIds, notifications, statuses, flow, questionnaire);
    }
    
    public ForumSupport withStaffRoles(List<Long> newStaffRoleIds)
    {
        return new ForumSupport(forumId, enabled, newStaffRoleIds, notifications, statuses, flow, questionnaire);
    }
    
    public ForumSupport withNotifications(ForumNotifications newNotifications)
    {
        return new ForumSupport(forumId, enabled, staffRoleIds, newNotifications, statuses, flow, questionnaire);
    }
    
    public ForumSupport withStatuses(List<ForumStatus> newStatuses)
    {
        return new ForumSupport(forumId, enabled, staffRoleIds, notifications, newStatuses, flow, questionnaire);
    }
    
    public ForumSupport withFlow(ForumFlow newFlow)
    {
        return new ForumSupport(forumId, enabled, staffRoleIds, notifications, statuses, newFlow, questionnaire);
    }
    
    public ForumSupport withQuestionnaire(ForumQuestionnaire newQuestionnaire)
    {
        return new ForumSupport(forumId, enabled, staffRoleIds, notifications, statuses, flow, newQuestionnaire);
    }
    
    /**
     * @return タグに対応するステータス。ステータスとして使っていないタグならnull
     */
    public ForumStatus status(long tagId)
    {
        return statuses.stream().filter(status -> status.tagId() == tagId).findFirst().orElse(null);
    }
    
    public boolean isStaff(Member member)
    {
        return member.getRoles().stream().anyMatch(role -> staffRoleIds.contains(role.getIdLong()));
    }
    
    /**
     * @param member 発言した人。もうサーバーにいなければnull
     */
    public ForumSpeaker speakerOf(Member member, long posterId)
    {
        if(member == null)
            return ForumSpeaker.OTHER;
        if(member.getIdLong() == posterId)
            return ForumSpeaker.POSTER;
        return isStaff(member) ? ForumSpeaker.STAFF : ForumSpeaker.OTHER;
    }
    
    /**
     * @param previousTagId これまでのステータス。タグが手で追加されてステータスが2つ以上付いていれば、これではない方を選ぶ
     * @return 付いているタグが表すステータス。無ければ {@link #NO_STATUS}
     */
    public long statusAmong(List<Long> appliedTagIds, long previousTagId)
    {
        List<Long> applied = appliedTagIds.stream().filter(tagId -> status(tagId) != null).collect(Collectors.toList());
        return applied.stream().filter(tagId -> tagId != previousTagId).findFirst()
                .orElse(applied.isEmpty() ? NO_STATUS : previousTagId);
    }
    
    /**
     * @return ステータスを statusTagId の1つだけにしたタグ。ステータスではないタグは残す
     */
    public List<Long> tagsWithStatus(List<Long> appliedTagIds, long statusTagId)
    {
        Stream<Long> statusTag = statusTagId == NO_STATUS ? Stream.empty() : Stream.of(statusTagId);
        return withinPostLimit(Stream.concat(statusTag, appliedTagIds.stream().filter(tagId -> status(tagId) == null)));
    }
    
    /**
     * @param answers 質問の文から回答への対応
     * @return 前の回答のタグを、いまの回答のタグに付け替えたタグ。ステータスと、回答に関係しないタグは残す
     */
    public List<Long> tagsWithAnswers(List<Long> appliedTagIds, Map<String,String> answers)
    {
        Set<Long> answerTagIds = questionnaire.answerTagIds();
        return withinPostLimit(Stream.of(
                appliedTagIds.stream().filter(tagId -> status(tagId) != null), 
                questionnaire.tagIdsFor(answers).stream(), 
                appliedTagIds.stream().filter(tagId -> status(tagId) == null && !answerTagIds.contains(tagId))).flatMap(tagIds -> tagIds));
    }
    
    /**
     * @param tagIds 残したい順
     * @return 1つの投稿に付けられる数を超える分を、後ろから外したタグ
     */
    private static List<Long> withinPostLimit(Stream<Long> tagIds)
    {
        return tagIds.distinct().limit(IPostContainer.MAX_POST_TAGS).collect(Collectors.toList());
    }
}
