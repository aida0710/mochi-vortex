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

/**
 * 対応を管理しているフォーラムの投稿1件の、いまの状態。
 *
 * @param postId         投稿（スレッド）のID
 * @param panelMessageId 操作ボタンの付いたメッセージのID
 * @param statusTagId    ステータスのタグのID。どのステータスでもなければ {@link ForumSupport#NO_STATUS}
 * @param silentSince    発言が止まった時刻。ステータスを変えたときと、解決したかを確認したときも、そこから数え直す
 * @param staffSpokeLast 最後に発言したのが、対応するロールのメンバーならtrue
 * @param askedPoster    解決したかを投稿者に確認し、返事を待っているならtrue
 */
public record ForumPost(long guildId, long forumId, long postId, long posterId, long panelMessageId, long statusTagId, 
        Instant silentSince, boolean staffSpokeLast, boolean askedPoster)
{
    public ForumPost withPanel(long newPanelMessageId)
    {
        return new ForumPost(guildId, forumId, postId, posterId, newPanelMessageId, statusTagId, silentSince, staffSpokeLast, askedPoster);
    }
    
    public ForumPost afterMessage(ForumSpeaker speaker, Instant sentAt)
    {
        return new ForumPost(guildId, forumId, postId, posterId, panelMessageId, statusTagId, sentAt, speaker == ForumSpeaker.STAFF, false);
    }
    
    public ForumPost afterStatusChange(long newStatusTagId, Instant changedAt)
    {
        return new ForumPost(guildId, forumId, postId, posterId, panelMessageId, newStatusTagId, changedAt, staffSpokeLast, false);
    }
    
    public ForumPost afterAsking(Instant askedAt)
    {
        return new ForumPost(guildId, forumId, postId, posterId, panelMessageId, statusTagId, askedAt, staffSpokeLast, true);
    }
}
