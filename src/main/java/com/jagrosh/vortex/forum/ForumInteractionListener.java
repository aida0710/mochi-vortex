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

import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.commands.Replies;
import com.jagrosh.vortex.i18n.Localizer;
import net.dv8tion.jda.api.components.label.Label;
import net.dv8tion.jda.api.components.textinput.TextInput;
import net.dv8tion.jda.api.components.textinput.TextInputStyle;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.events.GenericEvent;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.EventListener;
import net.dv8tion.jda.api.interactions.callbacks.IMessageEditCallback;
import net.dv8tion.jda.api.interactions.callbacks.IReplyCallback;
import net.dv8tion.jda.api.modals.Modal;

/**
 * 対応管理のボタンと、理由を入力するモーダルを受け取る。使ってよい人かを確かめ、変更は {@link ForumPostHandler} に任せる。
 */
public class ForumInteractionListener implements EventListener
{
    private final static String REASON_INPUT = "reason";
    // 操作パネルの埋め込みの欄（1,024文字）に収まり、読み切れる長さ
    private final static int MAX_REASON_LENGTH = 500;
    
    private final Vortex vortex;
    
    public ForumInteractionListener(Vortex vortex)
    {
        this.vortex = vortex;
    }

    @Override
    public void onEvent(GenericEvent event)
    {
        if(event instanceof ButtonInteractionEvent button && button.getComponentId().startsWith(ForumButtonId.PREFIX))
            onButton(button);
        else if(event instanceof ModalInteractionEvent modal && modal.getModalId().startsWith(ForumButtonId.PREFIX))
            onReasonEntered(modal);
    }
    
    private void onButton(ButtonInteractionEvent event)
    {
        ManagedPost managed = vortex.getForumPostHandler().managedPost(event.getChannelIdLong());
        if(managed == null)
        {
            refuse(event, "forum.notManaged");
            return;
        }
        boolean isResolveButton = event.getComponentId().equals(ForumButtonId.RESOLVE);
        long statusTagId = isResolveButton ? managed.support().flow().resolvedTagId() : ForumButtonId.tagId(event.getComponentId());
        String refusal = isResolveButton ? refusalOfResolve(event.getMember(), managed) : refusalOfStatus(event.getMember(), managed, statusTagId);
        if(refusal != null)
            refuse(event, refusal);
        // 「解決した」は投稿者も押すので、理由は求めない
        else if(!isResolveButton && managed.support().status(statusTagId).requiresReason())
            event.replyModal(reasonModal(managed.forum(), statusTagId, vortex.localizer(event.getGuild()))).queue();
        else
            changeStatus(event, new StatusChange(statusTagId, event.getMember().getAsMention(), null));
    }
    
    /**
     * @return 「解決した」を断る理由の文のキー。断らないならnull
     */
    private static String refusalOfResolve(Member member, ManagedPost managed)
    {
        boolean isPoster = member.getIdLong() == managed.post().posterId();
        if(!isPoster && !managed.support().isStaff(member))
            return "forum.resolveNotAllowed";
        return refusalOfChange(managed, managed.support().flow().resolvedTagId());
    }
    
    /**
     * @return ステータスのボタンを断る理由の文のキー。断らないならnull
     */
    private static String refusalOfStatus(Member member, ManagedPost managed, long statusTagId)
    {
        return managed.support().isStaff(member) ? refusalOfChange(managed, statusTagId) : "forum.staffOnly";
    }
    
    private static String refusalOfChange(ManagedPost managed, long statusTagId)
    {
        // ボタンを付けたあとに、設定やタグが変えられた
        if(managed.support().status(statusTagId) == null)
            return "forum.statusRemoved";
        return managed.post().statusTagId() == statusTagId ? "forum.alreadySet" : null;
    }
    
    private static Modal reasonModal(ManagedForum forum, long statusTagId, Localizer t)
    {
        TextInput reason = TextInput.create(REASON_INPUT, TextInputStyle.PARAGRAPH).setRequiredRange(1, MAX_REASON_LENGTH).build();
        return Modal.create(ForumButtonId.ofReason(statusTagId), t.text("forum.reason.title", forum.channel().getAvailableTagById(statusTagId).getName()))
                .addComponents(Label.of(t.text("forum.field.reason"), reason))
                .build();
    }
    
    private void onReasonEntered(ModalInteractionEvent event)
    {
        ManagedPost managed = vortex.getForumPostHandler().managedPost(event.getChannelIdLong());
        long statusTagId = ForumButtonId.tagId(event.getModalId());
        // 入力しているあいだに、設定やステータスが変わることがある
        String refusal = managed == null ? "forum.notManaged" : refusalOfStatus(event.getMember(), managed, statusTagId);
        if(refusal != null)
            refuse(event, refusal);
        else
            changeStatus(event, new StatusChange(statusTagId, event.getMember().getAsMention(), event.getValue(REASON_INPUT).getAsString()));
    }
    
    private void refuse(IReplyCallback event, String key)
    {
        event.reply(Replies.error(vortex.localizer(event.getGuild()).text(key))).setEphemeral(true).queue();
    }
    
    /**
     * 応答は3秒以内に返す必要があるので、受け取ったことだけを先に知らせる。変わったことは、操作パネルの表示で分かる。
     */
    private <T extends IMessageEditCallback & IReplyCallback> void changeStatus(T event, StatusChange change)
    {
        event.deferEdit().queue();
        vortex.getForumPostHandler().changeStatusByButton(event.getChannelIdLong(), change, () -> 
                event.getHook().sendMessage(Replies.error(vortex.localizer(event.getGuild()).text("forum.changeFailed"))).setEphemeral(true).queue());
    }
}
