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

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.entities.MessageType;
import net.dv8tion.jda.api.requests.Route;
import net.dv8tion.jda.api.utils.TimeUtil;
import net.dv8tion.jda.api.utils.data.DataArray;
import net.dv8tion.jda.api.utils.data.DataObject;
import net.dv8tion.jda.api.utils.messages.MessageCreateData;
import net.dv8tion.jda.api.utils.messages.MessageEditData;
import net.dv8tion.jda.internal.requests.RestActionImpl;

/**
 * フォーラムの投稿の、IDを指定した読み取りと変更。応答を待つので、イベントを受け取るスレッドからは呼ばない。
 * JDAはアーカイブされたスレッドをキャッシュから外し、IDから取り直す手段も持たない。発言が止まった投稿はアーカイブされているので、
 * ThreadChannel を使わずに、RESTのAPIを直接呼ぶ。
 */
public class ForumPostClient
{
    // 最後の発言を探すときに読む、メッセージの数。Botのメッセージが続いても、その前の発言に届く数にする
    private final static int RECENT_MESSAGES = 20;
    
    /**
     * @param name 投稿のタイトル
     */
    public record PostState(String name, List<Long> appliedTagIds, boolean archived) {}
    
    public record UserMessage(long authorId, Instant sentAt) {}
    
    /** 投稿の中の、メッセージ1つ */
    public record PostMessage(long postId, long messageId) {}
    
    public PostState fetch(JDA jda, long postId)
    {
        DataObject post = new RestActionImpl<DataObject>(jda, Route.Channels.GET_CHANNEL.compile(Long.toUnsignedString(postId)), 
                (response, request) -> response.getObject()).complete();
        List<Long> appliedTagIds = post.optArray("applied_tags").orElseGet(DataArray::empty).stream(DataArray::getUnsignedLong).collect(Collectors.toList());
        return new PostState(post.getString("name"), appliedTagIds, post.getObject("thread_metadata").getBoolean("archived"));
    }
    
    /**
     * タグを付け替える。アーカイブされた投稿のタグは変えられないので、アーカイブも同時に解除する。
     */
    public void replaceTags(JDA jda, long postId, List<Long> tagIds)
    {
        modify(jda, postId, DataObject.empty()
                .put("archived", false)
                .put("applied_tags", tagIds.stream().map(Long::toUnsignedString).collect(Collectors.toList())));
    }
    
    public void archive(JDA jda, long postId)
    {
        modify(jda, postId, DataObject.empty().put("archived", true));
    }
    
    public void unarchive(JDA jda, long postId)
    {
        modify(jda, postId, DataObject.empty().put("archived", false));
    }
    
    private static void modify(JDA jda, long postId, DataObject changes)
    {
        new RestActionImpl<Void>(jda, Route.Channels.MODIFY_CHANNEL.compile(Long.toUnsignedString(postId)), changes).complete();
    }
    
    /**
     * アーカイブされた投稿に送ると、アーカイブは解除される。
     *
     * @return 送ったメッセージのID
     */
    public long send(JDA jda, long postId, MessageCreateData message)
    {
        return new RestActionImpl<Long>(jda, Route.Messages.SEND_MESSAGE.compile(Long.toUnsignedString(postId)), message.toData(), 
                (response, request) -> response.getObject().getUnsignedLong("id")).complete();
    }
    
    /**
     * アーカイブされた投稿のメッセージは書き換えられないので、先にアーカイブを解除しておく。
     */
    public void edit(JDA jda, PostMessage target, MessageEditData message)
    {
        Route.CompiledRoute route = Route.Messages.EDIT_MESSAGE.compile(Long.toUnsignedString(target.postId()), Long.toUnsignedString(target.messageId()));
        new RestActionImpl<Void>(jda, route, message.toData()).complete();
    }
    
    /**
     * @return 人が最後に送ったメッセージ。最近のメッセージの中に無ければ空
     */
    public Optional<UserMessage> latestUserMessage(JDA jda, long postId)
    {
        Route.CompiledRoute route = Route.Messages.GET_MESSAGE_HISTORY.compile(Long.toUnsignedString(postId))
                .withQueryParams("limit", Integer.toString(RECENT_MESSAGES));
        // 新しい順に返る
        DataArray messages = new RestActionImpl<DataArray>(jda, route, (response, request) -> response.getArray()).complete();
        return messages.stream(DataArray::getObject)
                .filter(message -> !message.getObject("author").getBoolean("bot") && !MessageType.fromId(message.getInt("type")).isSystem())
                .findFirst()
                .map(message -> new UserMessage(message.getObject("author").getUnsignedLong("id"), 
                        TimeUtil.getTimeCreated(message.getUnsignedLong("id")).toInstant()));
    }
}
