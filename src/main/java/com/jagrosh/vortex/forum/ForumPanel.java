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

import com.jagrosh.vortex.i18n.Localizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.channel.concrete.ForumChannel;
import net.dv8tion.jda.api.entities.channel.forums.ForumTag;
import net.dv8tion.jda.api.utils.MarkdownSanitizer;
import net.dv8tion.jda.api.utils.MarkdownUtil;
import net.dv8tion.jda.api.utils.TimeFormat;
import net.dv8tion.jda.api.utils.messages.MessageCreateBuilder;
import net.dv8tion.jda.api.utils.messages.MessageCreateData;

/**
 * 対応管理でBotが送るメッセージ（投稿の操作パネル、投稿者への確認、通知先への通知と返信待ちの一覧）の組み立て。
 */
public class ForumPanel
{
    private final static String POST_URL = "https://discord.com/channels/%s/%s";
    
    private final ForumChannel forum;
    private final ForumSupport support;
    private final Localizer t;
    
    public ForumPanel(ForumChannel forum, ForumSupport support, Localizer t)
    {
        this.forum = forum;
        this.support = support;
        this.t = t;
    }
    
    /**
     * @param change いまのステータスにした変更
     */
    public MessageCreateData panel(StatusChange change)
    {
        boolean canResolve = support.flow().resolvedTagId() != ForumSupport.NO_STATUS;
        EmbedBuilder embed = new EmbedBuilder()
                .setTitle(t.text("forum.panel.title"))
                .setDescription(t.text(canResolve ? "forum.panel.descriptionWithResolve" : "forum.panel.description"));
        addChange(embed, change);
        return new MessageCreateBuilder()
                .setEmbeds(embed.build())
                .setComponents(buttonRows(change.statusTagId(), canResolve))
                .build();
    }
    
    /**
     * @param statusTagId いまのステータス。このステータスのボタンは押せないようにする
     */
    private List<ActionRow> buttonRows(long statusTagId, boolean canResolve)
    {
        List<Button> statusButtons = support.statuses().stream()
                .map(status -> Button.of(status.buttonStyle().buttonStyle, ForumButtonId.ofStatus(status.tagId()), tagName(status.tagId()))
                        .withDisabled(status.tagId() == statusTagId))
                .collect(Collectors.toList());
        List<ActionRow> rows = new ArrayList<>(ActionRow.partitionOf(statusButtons));
        if(canResolve)
            rows.add(ActionRow.of(resolveButton().withDisabled(support.flow().isResolved(statusTagId))));
        return rows;
    }
    
    private Button resolveButton()
    {
        return Button.success(ForumButtonId.RESOLVE, t.text("forum.button.resolve"));
    }
    
    /**
     * @return 解決したかを投稿者に確認するメッセージ。投稿者だけに通知が届く
     */
    public MessageCreateData question(long posterId)
    {
        String resolvedName = tagName(support.flow().resolvedTagId());
        return new MessageCreateBuilder()
                .setContent(t.text("forum.question", "<@" + posterId + ">", support.flow().inactiveDays(), resolvedName))
                .setAllowedMentions(Set.of())
                .mentionUsers(posterId)
                .setComponents(ActionRow.of(resolveButton()))
                .build();
    }
    
    public MessageCreateData notification(long postId, String postName, StatusChange change)
    {
        EmbedBuilder embed = new EmbedBuilder()
                .setTitle(postName, postUrl(postId))
                .setDescription(forum.getAsMention());
        addChange(embed, change);
        return new MessageCreateBuilder().setEmbeds(embed.build()).build();
    }
    
    /**
     * @param listed     一覧に出す投稿
     * @param totalCount 一覧に出さないものも含めた、返信待ちの投稿の数
     */
    public MessageCreateData waitingPosts(List<WaitingPost> listed, int totalCount)
    {
        String lines = listed.stream().map(this::waitingPostLine).collect(Collectors.joining("\n"));
        if(totalCount > listed.size())
            lines += "\n" + t.text("forum.digest.more", totalCount - listed.size());
        return new MessageCreateBuilder()
                .setEmbeds(new EmbedBuilder()
                        .setTitle(t.text("forum.digest.title", totalCount))
                        .setDescription(t.text("forum.digest.description", forum.getAsMention()) + "\n\n" + lines)
                        .build())
                .build();
    }
    
    private String waitingPostLine(WaitingPost waiting)
    {
        ForumPost post = waiting.post();
        // 角かっこが残っていると、リンクの範囲がずれる
        String name = MarkdownSanitizer.escape(waiting.name()).replace("[", "\\[").replace("]", "\\]");
        return "- " + MarkdownUtil.maskedLink(name, postUrl(post.postId())) + " — " + tagName(post.statusTagId()) 
                + " " + TimeFormat.RELATIVE.format(post.silentSince());
    }
    
    private String postUrl(long postId)
    {
        return POST_URL.formatted(forum.getGuild().getId(), Long.toUnsignedString(postId));
    }
    
    private void addChange(EmbedBuilder embed, StatusChange change)
    {
        embed.addField(t.text("forum.field.status"), 
                change.statusTagId() == ForumSupport.NO_STATUS ? t.text("forum.noStatus") : tagName(change.statusTagId()), true);
        if(change.changedBy() != null)
            embed.addField(t.text("forum.field.changedBy"), change.changedBy(), true);
        if(change.reason() != null)
            embed.addField(t.text("forum.field.reason"), change.reason(), false);
    }
    
    private String tagName(long tagId)
    {
        ForumTag tag = forum.getAvailableTagById(tagId);
        return tag == null ? t.text("forum.noStatus") : tag.getName();
    }
}
