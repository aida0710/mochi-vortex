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
import com.jagrosh.vortex.database.managers.ForumPostManager;
import com.jagrosh.vortex.forum.ForumFlow.SilenceStep;
import com.jagrosh.vortex.forum.ForumPostClient.PostMessage;
import com.jagrosh.vortex.forum.ForumPostClient.PostState;
import com.jagrosh.vortex.forum.ForumPostClient.UserMessage;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.utils.KeyedExecutor;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executor;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.channel.concrete.ForumChannel;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.exceptions.ErrorResponseException;
import net.dv8tion.jda.api.requests.ErrorResponse;
import net.dv8tion.jda.api.utils.messages.MessageCreateData;
import net.dv8tion.jda.api.utils.messages.MessageEditData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 対応を管理しているフォーラムの投稿について、発言・タグの変更・ボタン・時間の経過に応じて、ステータスを変える。
 * 同じ投稿の処理は1つずつ順に、イベントを受け取るスレッドとは別のスレッドで動かす。
 */
public class ForumPostHandler
{
    private final static Logger LOG = LoggerFactory.getLogger(ForumPostHandler.class);
    // 1つの投稿で順番待ちにできる処理の数。連投されても、ほかのサーバーの処理に使うメモリーを圧迫しない数にする
    private final static int MAX_WAITING_PER_POST = 50;
    
    private final Vortex vortex;
    private final ForumPostClient client;
    private final Clock clock;
    private final KeyedExecutor tasksByPost;
    
    public ForumPostHandler(Vortex vortex, ForumPostClient client, Clock clock, Executor threads)
    {
        this.vortex = vortex;
        this.client = client;
        this.clock = clock;
        this.tasksByPost = new KeyedExecutor(threads, 1, MAX_WAITING_PER_POST);
    }
    
    // ---- Discordのイベント
    
    /**
     * @param message 人が送ったメッセージ（Botのメッセージは、運営の返信や投稿者の発言として数えない）
     */
    public void onMessage(Message message)
    {
        if(message.getType().isSystem() || !(message.getGuildChannel() instanceof ThreadChannel post))
            return;
        Guild guild = message.getGuild();
        long forumId = post.getParentChannel().getIdLong();
        if(managedForum(guild, forumId) == null)
            return;
        long postId = post.getIdLong();
        long posterId = post.getOwnerIdLong();
        Member speaker = message.getMember();
        Instant sentAt = message.getTimeCreated().toInstant();
        // フォーラムでは、投稿の最初のメッセージのIDが、投稿のIDと同じになる。
        // 投稿の作成のイベントの時点では、最初のメッセージがまだ無く、Botから送信できないことがある
        boolean isFirstMessage = message.getIdLong() == postId;
        inOrder(postId, () -> 
        {
            ManagedForum forum = managedForum(guild, forumId);
            ForumPost managed = posts().find(postId);
            if(forum == null)
                return;
            if(managed != null)
                applyMessage(new ManagedPost(forum, managed), new SpokenMessage(speaker, sentAt));
            else if(isFirstMessage)
                startManaging(forum, postId, posterId);
        });
    }
    
    /**
     * @param speaker 発言した人。もうサーバーにいなければnull
     */
    private record SpokenMessage(Member speaker, Instant sentAt) {}
    
    /**
     * 投稿のタグが変えられたとき。Bot自身が変えたときにも届く。
     */
    public void onTagsChanged(ThreadChannel thread, List<Long> appliedTagIds)
    {
        long postId = thread.getIdLong();
        inOrder(postId, () -> 
        {
            ManagedPost managed = managedPost(postId);
            // イベントを受け取ったあとに、ボタンなどで変わっていることがあるので、いまのタグを読み直して判断する
            if(managed != null && taggedStatus(managed, appliedTagIds) != managed.post().statusTagId())
                adoptTaggedStatus(managed, client.fetch(managed.forum().jda(), postId));
        });
    }
    
    public void onPostDeleted(long postId)
    {
        inOrder(postId, () -> posts().delete(postId));
    }
    
    public void onForumDeleted(long forumId)
    {
        posts().deleteAllIn(forumId);
    }
    
    // ---- ボタン
    
    /**
     * @return 対応を管理していない投稿か、管理が無効になっていればnull
     */
    ManagedPost managedPost(long postId)
    {
        ForumPost post = posts().find(postId);
        if(post == null)
            return null;
        ManagedForum forum = managedForum(vortex.getShardManager().getGuildById(post.guildId()), post.forumId());
        return forum == null ? null : new ManagedPost(forum, post);
    }
    
    /**
     * @param onFailure 変えられなかったときに呼ぶ
     */
    void changeStatusByButton(long postId, StatusChange change, Runnable onFailure)
    {
        inOrder(postId, () -> 
        {
            ManagedPost managed = managedPost(postId);
            if(managed == null)
                onFailure.run();
            else
                changeStatus(managed, change);
        }, onFailure);
    }
    
    /**
     * 投稿者の回答を、質問のメッセージと投稿のタグに反映する。
     *
     * @param onFailure 反映できなかったときに呼ぶ
     */
    void applyAnswers(long postId, SubmittedAnswers submitted, Runnable onFailure)
    {
        Instant submittedAt = clock.instant();
        inOrder(postId, () -> 
        {
            ManagedPost managed = managedPost(postId);
            if(managed == null)
            {
                onFailure.run();
                return;
            }
            ManagedForum forum = managed.forum();
            PostState state = client.fetch(forum.jda(), postId);
            replaceTags(forum, new TagReplacement(postId, state, forum.support().tagsWithAnswers(state.appliedTagIds(), submitted.answers())));
            client.edit(forum.jda(), new PostMessage(postId, submitted.messageId()), 
                    MessageEditData.fromCreateData(questionnaireMessage(forum).message(submitted.answers())));
            // 発言として数えないと、運営の返信に回答だけで応じた投稿が、発言が無いものとして解決済みになる
            applyMessage(managed, new SpokenMessage(submitted.poster(), submittedAt));
        }, onFailure);
    }
    
    // ---- 定期処理
    
    /**
     * 発言が止まった投稿を探し、解決したかを投稿者に確認するか、解決済みにする。
     */
    public void checkInactivePosts()
    {
        try
        {
            vortex.getShardManager().getGuildCache().forEach(this::checkInactivePosts);
        }
        // 例外を外へ出すと、以後の定期処理が動かなくなる
        catch(RuntimeException failure)
        {
            LOG.error("Failed to check inactive forum posts", failure);
        }
    }
    
    private void checkInactivePosts(Guild guild)
    {
        for(ForumSupport support: vortex.getForumSupportService().supports(guild))
        {
            ForumFlow flow = support.flow();
            if(!support.enabled() || !flow.resolvesInactive())
                continue;
            for(ForumPost inactive: posts().findInactive(support.forumId(), flow.staffRepliedTagId(), flow.inactiveBefore(clock.instant())))
                inOrder(inactive.postId(), () -> advanceInactivePost(inactive.postId()));
        }
    }
    
    private void advanceInactivePost(long postId)
    {
        ManagedPost managed = managedPost(postId);
        if(managed == null)
            return;
        ForumFlow flow = managed.support().flow();
        SilenceStep step = flow.stepFor(managed.post(), clock.instant());
        if(step == SilenceStep.WAIT)
            return;
        // Botが止まっていたあいだの、タグの変更と発言を取り込む
        PostState state = client.fetch(managed.forum().jda(), postId);
        if(adoptTaggedStatus(managed, state) || adoptMissedMessage(managed))
            return;
        if(step == SilenceStep.ASK_POSTER)
        {
            client.send(managed.forum().jda(), postId, panel(managed.forum()).question(managed.post().posterId()));
            posts().save(managed.post().afterAsking(clock.instant()));
            return;
        }
        changeStatus(managed, StatusChange.automatic(flow.resolvedTagId(), text(managed.forum()).text("forum.change.inactive", flow.inactiveDays())));
        // アーカイブされていた投稿は元に戻し、動きの無い投稿がフォーラムの一覧の上に出てこないようにする
        if(state.archived() && !closes(managed.forum(), flow.resolvedTagId()))
            client.archive(managed.forum().jda(), postId);
    }
    
    /**
     * @return 記録よりあとの発言があり、取り込んだならtrue
     */
    private boolean adoptMissedMessage(ManagedPost managed)
    {
        Optional<UserMessage> latest = client.latestUserMessage(managed.forum().jda(), managed.post().postId());
        // 記録は秒の単位なので、そろえて比べる
        if(latest.isEmpty() || !latest.get().sentAt().truncatedTo(ChronoUnit.SECONDS).isAfter(managed.post().silentSince()))
            return false;
        applyMessage(managed, new SpokenMessage(managed.forum().guild().getMemberById(latest.get().authorId()), latest.get().sentAt()));
        return true;
    }
    
    // ---- 投稿の状態の更新
    
    private void startManaging(ManagedForum forum, long postId, long posterId)
    {
        ForumSupport support = forum.support();
        PostState state = client.fetch(forum.jda(), postId);
        long openedTagId = support.flow().openedTagId();
        long statusTagId = openedTagId == ForumSupport.NO_STATUS ? support.statusAmong(state.appliedTagIds(), ForumSupport.NO_STATUS) : openedTagId;
        StatusChange opened = StatusChange.automatic(statusTagId, null);
        replaceTags(forum, new TagReplacement(postId, state, support.tagsWithStatus(state.appliedTagIds(), statusTagId)));
        long panelMessageId = client.send(forum.jda(), postId, panel(forum).panel(opened));
        posts().save(new ForumPost(forum.guild().getIdLong(), support.forumId(), postId, posterId, panelMessageId, statusTagId, clock.instant(), false, false));
        sendNotification(forum, panel(forum).notification(postId, state.name(), opened), statusTagId);
        if(support.questionnaire().hasQuestions())
            client.send(forum.jda(), postId, questionnaireMessage(forum).message(Map.of()));
    }
    
    private void applyMessage(ManagedPost managed, SpokenMessage message)
    {
        ForumSpeaker speaker = managed.support().speakerOf(message.speaker(), managed.post().posterId());
        ForumPost spoken = managed.post().afterMessage(speaker, message.sentAt());
        posts().save(spoken);
        long statusTagId = managed.support().flow().statusAfterMessage(spoken.statusTagId(), speaker);
        if(statusTagId != spoken.statusTagId())
            changeStatus(managed.with(spoken), StatusChange.automatic(statusTagId, 
                    text(managed.forum()).text(speaker == ForumSpeaker.STAFF ? "forum.change.staffReplied" : "forum.change.reopened")));
    }
    
    private static long taggedStatus(ManagedPost managed, List<Long> appliedTagIds)
    {
        return managed.support().statusAmong(appliedTagIds, managed.post().statusTagId());
    }
    
    /**
     * @return タグが手で変えられていて、記録と操作パネルを合わせたならtrue
     */
    private boolean adoptTaggedStatus(ManagedPost managed, PostState state)
    {
        long statusTagId = taggedStatus(managed, state.appliedTagIds());
        if(statusTagId == managed.post().statusTagId())
            return false;
        changeStatus(managed, StatusChange.automatic(statusTagId, text(managed.forum()).text("forum.change.tag")));
        return true;
    }
    
    private void changeStatus(ManagedPost managed, StatusChange change)
    {
        ManagedForum forum = managed.forum();
        long postId = managed.post().postId();
        PostState state = client.fetch(forum.jda(), postId);
        replaceTags(forum, new TagReplacement(postId, state, forum.support().tagsWithStatus(state.appliedTagIds(), change.statusTagId())));
        ForumPost changed = managed.post().afterStatusChange(change.statusTagId(), clock.instant());
        posts().save(changed);
        updatePanel(managed.with(changed), change);
        sendNotification(forum, panel(forum).notification(postId, state.name(), change), change.statusTagId());
        // 閉じた投稿のメッセージは書き換えられないので、最後に閉じる
        if(closes(forum, change.statusTagId()))
            client.archive(forum.jda(), postId);
    }
    
    /**
     * @param state  変える前の、Discordでの状態
     * @param tagIds 変えたあとのタグ
     */
    private record TagReplacement(long postId, PostState state, List<Long> tagIds) {}
    
    private void replaceTags(ManagedForum forum, TagReplacement replacement)
    {
        PostState state = replacement.state();
        boolean isTagged = Set.copyOf(replacement.tagIds()).equals(Set.copyOf(state.appliedTagIds()));
        // アーカイブされたままではBotのメッセージを書き換えられないので、タグが同じでも解除する
        if(!isTagged || state.archived())
            client.replaceTags(forum.jda(), replacement.postId(), replacement.tagIds());
    }
    
    private static boolean closes(ManagedForum forum, long statusTagId)
    {
        ForumStatus status = forum.support().status(statusTagId);
        return status != null && status.closes();
    }
    
    private void updatePanel(ManagedPost managed, StatusChange change)
    {
        ForumPost post = managed.post();
        MessageCreateData panel = panel(managed.forum()).panel(change);
        try
        {
            client.edit(managed.forum().jda(), new PostMessage(post.postId(), post.panelMessageId()), MessageEditData.fromCreateData(panel));
        }
        catch(ErrorResponseException failure)
        {
            if(failure.getErrorResponse() != ErrorResponse.UNKNOWN_MESSAGE)
                throw failure;
            // 操作パネルが削除されていたら、送り直す
            posts().save(post.withPanel(client.send(managed.forum().jda(), post.postId(), panel)));
        }
    }
    
    private void sendNotification(ManagedForum forum, MessageCreateData notification, long statusTagId)
    {
        ForumStatus status = forum.support().status(statusTagId);
        if(status != null && status.notifies())
            ForumNotifier.send(forum, notification);
    }
    
    // ---- 部品
    
    private ForumPostManager posts()
    {
        return vortex.getDatabase().forumPosts;
    }
    
    private Localizer text(ManagedForum forum)
    {
        return vortex.localizer(forum.guild());
    }
    
    private ForumPanel panel(ManagedForum forum)
    {
        return new ForumPanel(forum.channel(), forum.support(), text(forum));
    }
    
    private ForumQuestionnaireMessage questionnaireMessage(ManagedForum forum)
    {
        return new ForumQuestionnaireMessage(forum.support().questionnaire(), text(forum));
    }
    
    /**
     * @param guild Botが参加していなければnull
     * @return 対応管理が有効でなければnull
     */
    private ManagedForum managedForum(Guild guild, long forumId)
    {
        ForumChannel channel = guild == null ? null : guild.getForumChannelById(forumId);
        if(channel == null)
            return null;
        ForumSupport support = vortex.getForumSupportService().support(channel);
        return support.enabled() ? new ManagedForum(channel, support) : null;
    }
    
    private void inOrder(long postId, Runnable task)
    {
        inOrder(postId, task, () -> {});
    }
    
    private void inOrder(long postId, Runnable task, Runnable onFailure)
    {
        tasksByPost.execute(postId, () -> 
        {
            try
            {
                task.run();
            }
            catch(RuntimeException failure)
            {
                boolean isPostDeleted = failure instanceof ErrorResponseException error && error.getErrorResponse() == ErrorResponse.UNKNOWN_CHANNEL;
                if(isPostDeleted)
                    posts().delete(postId);
                else
                    LOG.warn("Could not update forum post {}", postId, failure);
                onFailure.run();
            }
        });
    }
}
