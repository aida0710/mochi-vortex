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
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.exceptions.ErrorResponseException;
import net.dv8tion.jda.api.requests.ErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 返信待ちの投稿の一覧を、フォーラムごとに設定された時刻に、1日1回、通知先へ送る。
 */
public class WaitingPostDigest
{
    private final static Logger LOG = LoggerFactory.getLogger(WaitingPostDigest.class);
    // タイトルを1件ずつDiscordから読むので、数を抑える。長いタイトルが並んでも、埋め込みの文字数の上限に収まる数でもある
    private final static int MAX_LISTED = 10;
    
    private final Vortex vortex;
    private final ForumPostClient client;
    private final Clock clock;
    private final Executor threads;
    private Instant checkedHour;
    
    public WaitingPostDigest(Vortex vortex, ForumPostClient client, Clock clock, Executor threads)
    {
        this.vortex = vortex;
        this.client = client;
        this.clock = clock;
        this.threads = threads;
        this.checkedHour = currentHour();
    }
    
    private Instant currentHour()
    {
        return clock.instant().truncatedTo(ChronoUnit.HOURS);
    }
    
    /**
     * 前に呼ばれたときから「時」が変わっていたら、その時刻に送る設定の一覧を送る。1時間に1回以上、同時に重ならないように呼ぶ。
     */
    public void sendWhenHourChanged()
    {
        Instant hour = currentHour();
        if(hour.equals(checkedHour))
            return;
        checkedHour = hour;
        try
        {
            vortex.getShardManager().getGuildCache().forEach(guild -> sendDigests(guild, hour));
        }
        // 例外を外へ出すと、以後の定期処理が動かなくなる
        catch(RuntimeException failure)
        {
            LOG.error("Failed to send the lists of waiting forum posts", failure);
        }
    }
    
    private void sendDigests(Guild guild, Instant hour)
    {
        ZoneId timezone = vortex.getDatabase().settings.getSettings(guild).getTimezone();
        int localHour = hour.atZone(timezone).getHour();
        vortex.getForumSupportService().supports(guild).stream()
                .filter(support -> support.enabled() && support.notifications().digestHour() == localHour)
                .map(support -> new ManagedForum(guild.getForumChannelById(support.forumId()), support))
                .forEach(forum -> threads.execute(() -> sendDigest(forum)));
    }
    
    private void sendDigest(ManagedForum forum)
    {
        try
        {
            List<ForumPost> waiting = waitingPosts(forum.support());
            List<WaitingPost> listed = new ArrayList<>();
            int deletedCount = 0;
            for(ForumPost post: waiting)
            {
                if(listed.size() == MAX_LISTED)
                    break;
                String name = nameOf(forum, post);
                if(name == null)
                    deletedCount++;
                else
                    listed.add(new WaitingPost(post, name));
            }
            if(!listed.isEmpty())
                ForumNotifier.send(forum, new ForumPanel(forum.channel(), forum.support(), vortex.localizer(forum.guild()))
                        .waitingPosts(listed, waiting.size() - deletedCount));
        }
        catch(RuntimeException failure)
        {
            LOG.warn("Could not send the list of waiting posts of forum {}", forum.support().forumId(), failure);
        }
    }
    
    /**
     * @return 待っている時間が長い順
     */
    private List<ForumPost> waitingPosts(ForumSupport support)
    {
        Instant now = clock.instant();
        return posts().findWithoutStaffReply(support.forumId()).stream()
                .filter(post -> support.flow().isWaitingForStaff(post, now))
                .sorted(Comparator.comparing(ForumPost::silentSince))
                .collect(Collectors.toList());
    }
    
    /**
     * @return 投稿のタイトル。Botが止まっていたあいだなどに削除されていれば、記録を消してnull
     */
    private String nameOf(ManagedForum forum, ForumPost post)
    {
        try
        {
            return client.fetch(forum.jda(), post.postId()).name();
        }
        catch(ErrorResponseException failure)
        {
            if(failure.getErrorResponse() != ErrorResponse.UNKNOWN_CHANNEL)
                throw failure;
            posts().delete(post.postId());
            return null;
        }
    }
    
    private ForumPostManager posts()
    {
        return vortex.getDatabase().forumPosts;
    }
}
