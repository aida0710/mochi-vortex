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

import com.jagrosh.vortex.forum.ForumFlow;
import com.jagrosh.vortex.forum.ForumNotifications;
import com.jagrosh.vortex.forum.ForumQuestion;
import com.jagrosh.vortex.forum.ForumQuestionnaire;
import com.jagrosh.vortex.forum.ForumQuestionnaireMessage;
import com.jagrosh.vortex.forum.ForumStatus;
import com.jagrosh.vortex.forum.ForumSupport;
import com.jagrosh.vortex.i18n.Localizer;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.concrete.ForumChannel;
import net.dv8tion.jda.api.utils.MarkdownUtil;

/**
 * /forum が表示する、フォーラム1つ分の設定の一覧。
 */
class ForumSupportListing
{
    private final ForumChannel forum;
    private final Localizer t;
    
    ForumSupportListing(ForumChannel forum, Localizer t)
    {
        this.forum = forum;
        this.t = t;
    }
    
    MessageEmbed embed(ForumSupport support)
    {
        ForumNotifications notifications = support.notifications();
        String staffRoles = support.staffRoleIds().stream().map(roleId -> "<@&" + roleId + ">").collect(Collectors.joining(" "));
        String statuses = support.statuses().stream().map(this::statusLine).collect(Collectors.joining("\n"));
        return new EmbedBuilder()
                .addField(t.text("forum.listing.state"), t.text(support.enabled() ? "forum.listing.enabled" : "forum.listing.disabled"), false)
                .addField(t.text("forum.listing.statuses"), statuses.isEmpty() ? t.text("display.none") : statuses, false)
                .addField(t.text("forum.listing.flow"), flowLines(support.flow()), false)
                .addField(t.text("forum.listing.questions"), questionLines(support.questionnaire()), false)
                .addField(t.text("forum.listing.staffRoles"), staffRoles.isEmpty() ? t.text("display.none") : staffRoles, false)
                .addField(t.text("forum.listing.notifyChannel"), 
                        notifications.channelId() == ForumNotifications.NO_CHANNEL ? t.text("display.none") : "<#" + notifications.channelId() + ">", false)
                .addField(t.text("forum.listing.digest"), 
                        notifications.sendsDigest() ? t.text("forum.listing.digestHour", notifications.digestHour()) : t.text("forum.listing.digestOff"), false)
                .build();
    }
    
    private String statusLine(ForumStatus status)
    {
        String line = tagName(status.tagId()) + " — " + t.text("forum.listing.style." + status.buttonStyle().key);
        if(status.requiresReason())
            line += " / " + t.text("forum.listing.requiresReason");
        if(status.notifies())
            line += " / " + t.text("forum.listing.notifies");
        if(status.closes())
            line += " / " + t.text("forum.listing.closes");
        return line;
    }
    
    private String flowLines(ForumFlow flow)
    {
        return String.join("\n", 
                t.text("forum.listing.opened", tagName(flow.openedTagId())),
                t.text("forum.listing.staffReplied", tagName(flow.staffRepliedTagId())),
                t.text("forum.listing.resolved", tagName(flow.resolvedTagId())),
                flow.inactiveDays() > 0 ? t.text("forum.listing.inactive", flow.inactiveDays()) : t.text("forum.listing.inactiveOff"),
                t.text(flow.reopens() ? "forum.listing.reopens" : "forum.listing.reopensOff"));
    }
    
    private String questionLines(ForumQuestionnaire questionnaire)
    {
        if(!questionnaire.hasQuestions())
            return t.text("display.none");
        String title = new ForumQuestionnaireMessage(questionnaire, t).title();
        String lines = questionnaire.questions().stream().map(this::questionLine).collect(Collectors.joining("\n"));
        return MarkdownUtil.bold(title) + "\n" + lines;
    }
    
    /**
     * 選択肢は最大で2,500文字になり、埋め込みの欄に収まらないので、数だけを出す。
     */
    private String questionLine(ForumQuestion question)
    {
        if(question.options().isEmpty())
            return question.label() + " — " + t.text("forum.listing.typed");
        String line = question.label() + " — " + t.text("forum.listing.choices", question.options().size());
        return question.tagIds().isEmpty() ? line : line + " / " + t.text("forum.listing.choiceTags", question.tagIds().size());
    }
    
    private String tagName(long tagId)
    {
        return tagId == ForumSupport.NO_STATUS ? t.text("forum.listing.unchanged") : forum.getAvailableTagById(tagId).getName();
    }
}
