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
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.events.GenericEvent;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.EventListener;
import net.dv8tion.jda.api.interactions.callbacks.IReplyCallback;

/**
 * 投稿者への質問の回答ボタンと、回答の入力画面を受け取る。回答してよい人かを確かめ、反映は {@link ForumPostHandler} に任せる。
 */
public class ForumAnswerListener implements EventListener
{
    private final Vortex vortex;
    
    public ForumAnswerListener(Vortex vortex)
    {
        this.vortex = vortex;
    }

    @Override
    public void onEvent(GenericEvent event)
    {
        if(event instanceof ButtonInteractionEvent button && button.getComponentId().equals(ForumButtonId.ANSWER))
            onButton(button);
        else if(event instanceof ModalInteractionEvent modal && modal.getModalId().equals(ForumButtonId.ANSWER))
            onAnswered(modal);
    }
    
    private void onButton(ButtonInteractionEvent event)
    {
        ManagedPost managed = vortex.getForumPostHandler().managedPost(event.getChannelIdLong());
        String refusal = refusal(event.getMember(), managed);
        if(refusal != null)
        {
            refuse(event, refusal);
            return;
        }
        ForumQuestionnaire questionnaire = managed.support().questionnaire();
        String title = new ForumQuestionnaireMessage(questionnaire, localizer(event)).title();
        event.replyModal(ForumAnswerModal.modal(title, questionnaire.questions(), ForumQuestionnaireMessage.answersIn(event.getMessage()))).queue();
    }
    
    /**
     * 応答は3秒以内に返す必要があるので、受け取ったことだけを先に知らせる。反映されたことは、質問のメッセージの表示で分かる。
     */
    private void onAnswered(ModalInteractionEvent event)
    {
        // 入力しているあいだに、設定が変わることがある
        String refusal = refusal(event.getMember(), vortex.getForumPostHandler().managedPost(event.getChannelIdLong()));
        if(refusal != null)
        {
            refuse(event, refusal);
            return;
        }
        event.deferEdit().queue();
        SubmittedAnswers submitted = new SubmittedAnswers(event.getMember(), event.getMessage().getIdLong(), ForumAnswerModal.answers(event.getValues()));
        vortex.getForumPostHandler().applyAnswers(event.getChannelIdLong(), submitted, () -> 
                event.getHook().sendMessage(Replies.error(localizer(event).text("forum.answerFailed"))).setEphemeral(true).queue());
    }
    
    /**
     * @param managed 対応を管理していない投稿ならnull
     * @return 断る理由の文のキー。断らないならnull
     */
    private static String refusal(Member member, ManagedPost managed)
    {
        if(managed == null)
            return "forum.notManaged";
        if(member.getIdLong() != managed.post().posterId())
            return "forum.answerNotAllowed";
        return managed.support().questionnaire().hasQuestions() ? null : "forum.questionsRemoved";
    }
    
    private void refuse(IReplyCallback event, String key)
    {
        event.reply(Replies.error(localizer(event).text(key))).setEphemeral(true).queue();
    }
    
    private Localizer localizer(IReplyCallback event)
    {
        return vortex.localizer(event.getGuild());
    }
}
