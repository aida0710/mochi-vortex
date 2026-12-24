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

import java.time.Duration;
import java.time.Instant;

/**
 * 投稿されてから解決するまでに、ステータスを自動で変える規則。
 * タグのIDが {@link ForumSupport#NO_STATUS} の場面では、ステータスを変えない。
 *
 * @param openedTagId       投稿されたときに付けるステータス
 * @param staffRepliedTagId 対応するロールのメンバーが返信したときのステータス
 * @param resolvedTagId     解決したときのステータス
 * @param inactiveDays      発言が何日無ければ解決済みにするか。0なら、しない
 * @param reopens           解決したあとに投稿者が発言したら、staffRepliedTagId に戻すならtrue
 */
public record ForumFlow(long openedTagId, long staffRepliedTagId, long resolvedTagId, int inactiveDays, boolean reopens)
{
    public final static int MAX_INACTIVE_DAYS = 30;
    // 返信のやりとりが続いている投稿を、返信待ちの一覧に入れないための時間
    private final static Duration WAITING_AFTER = Duration.ofHours(24);
    /** 何も自動で変えない */
    public final static ForumFlow MANUAL = new ForumFlow(ForumSupport.NO_STATUS, ForumSupport.NO_STATUS, ForumSupport.NO_STATUS, 0, false);
    
    /**
     * 発言が無い投稿に、次に行うこと。
     */
    public enum SilenceStep
    {
        WAIT,
        /** 解決したかを、投稿者に確認する */
        ASK_POSTER,
        RESOLVE
    }
    
    /**
     * @return 発言を受けて変えたあとのステータス。変えないなら、渡されたステータス
     */
    public long statusAfterMessage(long statusTagId, ForumSpeaker speaker)
    {
        if(staffRepliedTagId == ForumSupport.NO_STATUS)
            return statusTagId;
        // ボタンでほかのステータスに変えてある投稿は、返信しても変えない
        boolean isFirstReply = speaker == ForumSpeaker.STAFF && (statusTagId == openedTagId || statusTagId == ForumSupport.NO_STATUS);
        boolean isReopened = speaker == ForumSpeaker.POSTER && reopens && isResolved(statusTagId);
        return isFirstReply || isReopened ? staffRepliedTagId : statusTagId;
    }
    
    public boolean isResolved(long statusTagId)
    {
        return resolvedTagId != ForumSupport.NO_STATUS && statusTagId == resolvedTagId;
    }
    
    /**
     * @return 発言の無い投稿を解決済みにするならtrue。保存したあとに必要なタグがDiscordで削除されていれば、設定があってもfalse
     */
    public boolean resolvesInactive()
    {
        return inactiveDays > 0 && staffRepliedTagId != ForumSupport.NO_STATUS && resolvedTagId != ForumSupport.NO_STATUS;
    }
    
    /**
     * @return 発言の止まった時刻がこれ以前の投稿は、発言が無いものとして扱う
     */
    public Instant inactiveBefore(Instant now)
    {
        return now.minus(Duration.ofDays(inactiveDays));
    }
    
    /**
     * @return 運営の返信を待っている投稿ならtrue。採用や開発中のように、運営がほかのステータスに変えた投稿は、対応が始まっているので含めない
     */
    public boolean isWaitingForStaff(ForumPost post, Instant now)
    {
        if(post.staffSpokeLast() || isResolved(post.statusTagId()))
            return false;
        if(post.statusTagId() == openedTagId)
            return true;
        return post.statusTagId() == staffRepliedTagId && !post.silentSince().isAfter(now.minus(WAITING_AFTER));
    }
    
    /**
     * 解決済みにするのは、返信したまま止まっている投稿だけ。採用や開発中のように、発言が無くても対応が続くステータスは変えない。
     */
    public SilenceStep stepFor(ForumPost post, Instant now)
    {
        if(!resolvesInactive() || post.statusTagId() != staffRepliedTagId || post.silentSince().isAfter(inactiveBefore(now)))
            return SilenceStep.WAIT;
        // 運営のほかの人の発言が最後なら、まだ解決していないかもしれないので、先に確認する
        return post.staffSpokeLast() || post.askedPoster() ? SilenceStep.RESOLVE : SilenceStep.ASK_POSTER;
    }
}
