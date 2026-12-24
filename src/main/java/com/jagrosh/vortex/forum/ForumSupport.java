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

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.attribute.IPostContainer;

/**
 * フォーラム1つ分の、投稿の対応を管理する設定。
 *
 * @param staffRoleIds    対応するロール。ボタンを操作でき、返信が運営の返信として扱われる
 * @param notifyChannelId ステータスの変更を知らせるチャンネル。知らせないなら {@link #NO_CHANNEL}
 * @param statuses        ステータスとして使うタグ。ボタンの並び順
 */
public record ForumSupport(long forumId, boolean enabled, List<Long> staffRoleIds, long notifyChannelId, List<ForumStatus> statuses, 
        ForumFlow flow, ForumQuestionnaire questionnaire)
{
    public final static long NO_STATUS = 0;
    public final static long NO_CHANNEL = 0;
    
    /**
     * @return まだ設定していないフォーラムの設定
     */
    public static ForumSupport unset(long forumId)
    {
        return new ForumSupport(forumId, false, List.of(), NO_CHANNEL, List.of(), ForumFlow.MANUAL, ForumQuestionnaire.NONE);
    }
    
    public ForumSupport withEnabled(boolean newEnabled)
    {
        return new ForumSupport(forumId, newEnabled, staffRoleIds, notifyChannelId, statuses, flow, questionnaire);
    }
    
    public ForumSupport withStaffRoles(List<Long> newStaffRoleIds)
    {
        return new ForumSupport(forumId, enabled, newStaffRoleIds, notifyChannelId, statuses, flow, questionnaire);
    }
    
    public ForumSupport withNotifyChannel(long newNotifyChannelId)
    {
        return new ForumSupport(forumId, enabled, staffRoleIds, newNotifyChannelId, statuses, flow, questionnaire);
    }
    
    public ForumSupport withStatuses(List<ForumStatus> newStatuses)
    {
        return new ForumSupport(forumId, enabled, staffRoleIds, notifyChannelId, newStatuses, flow, questionnaire);
    }
    
    public ForumSupport withFlow(ForumFlow newFlow)
    {
        return new ForumSupport(forumId, enabled, staffRoleIds, notifyChannelId, statuses, newFlow, questionnaire);
    }
    
    public ForumSupport withQuestionnaire(ForumQuestionnaire newQuestionnaire)
    {
        return new ForumSupport(forumId, enabled, staffRoleIds, notifyChannelId, statuses, flow, newQuestionnaire);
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
     * @return ステータスを statusTagId の1つだけにしたタグ。ステータスではないタグは残すが、1つの投稿に付けられる数を超えるなら後ろから外す
     */
    public List<Long> tagsWithStatus(List<Long> appliedTagIds, long statusTagId)
    {
        List<Long> tagIds = new ArrayList<>();
        if(statusTagId != NO_STATUS)
            tagIds.add(statusTagId);
        appliedTagIds.stream()
                .filter(tagId -> status(tagId) == null && !tagIds.contains(tagId))
                .limit(IPostContainer.MAX_POST_TAGS - tagIds.size())
                .forEach(tagIds::add);
        return tagIds;
    }
}
