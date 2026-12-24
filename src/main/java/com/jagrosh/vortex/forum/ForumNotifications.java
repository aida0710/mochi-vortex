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

/**
 * フォーラム1つ分の、運営への通知の設定。
 *
 * @param channelId  ステータスの変更と、返信待ちの投稿の一覧を送るチャンネル。通知しないなら {@link #NO_CHANNEL}
 * @param digestHour 返信待ちの投稿の一覧を毎日送る時刻（サーバーのタイムゾーンの、0〜23時）。送らないなら {@link #NO_DIGEST}
 */
public record ForumNotifications(long channelId, int digestHour)
{
    public final static long NO_CHANNEL = 0;
    public final static int NO_DIGEST = -1;
    public final static int MAX_HOUR = 23;
    
    public final static ForumNotifications NONE = new ForumNotifications(NO_CHANNEL, NO_DIGEST);
    
    /**
     * チャンネルが無ければ一覧も送れないので、NO_CHANNEL を渡すと、一覧の時刻も外す。
     */
    public ForumNotifications withChannel(long newChannelId)
    {
        return newChannelId == NO_CHANNEL ? NONE : new ForumNotifications(newChannelId, digestHour);
    }
    
    public ForumNotifications withDigestHour(int newDigestHour)
    {
        return new ForumNotifications(channelId, newDigestHour);
    }
    
    public boolean sendsDigest()
    {
        return digestHour != NO_DIGEST;
    }
}
