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
package com.jagrosh.vortex.channelexport;

import org.json.JSONObject;

/**
 * 依頼されたエクスポート1件の状態。
 *
 * @param id              エクスポートごとのランダムな値。ダウンロードのURLに使う
 * @param channelId       エクスポートするよう指定されたチャンネル
 * @param includesThreads 指定されたチャンネルのスレッドも含めるならtrue
 * @param channelsDone    書き出しを終えたチャンネルの数
 * @param channelsTotal   書き出すチャンネルの数。まだ調べていなければ0
 * @param sizeBytes       保存した量。完了後はZIPファイルの大きさ
 * @param unsavedFiles    上限を超えた、または取得に失敗したために保存しなかったファイルの数
 */
public record ChannelExport(String id, long guildId, long channelId, String channelName, boolean includesThreads, 
        long requesterId, String requesterName, long createdEpochSeconds, Status status, 
        int channelsDone, int channelsTotal, long messageCount, long sizeBytes, int unsavedFiles)
{
    public enum Status
    {
        QUEUED, RUNNING, COMPLETED, FAILED
    }
    
    /**
     * エクスポートの依頼の内容。
     *
     * @param channelId       エクスポートするチャンネル
     * @param includesThreads そのチャンネルのスレッドも含めるならtrue
     */
    public record Request(long guildId, long channelId, String channelName, boolean includesThreads, long requesterId, String requesterName) {}
    
    /**
     * @return 依頼を受け付けた直後の状態
     */
    public static ChannelExport queued(String id, Request request, long createdEpochSeconds)
    {
        return new ChannelExport(id, request.guildId(), request.channelId(), request.channelName(), request.includesThreads(), 
                request.requesterId(), request.requesterName(), createdEpochSeconds, Status.QUEUED, 0, 0, 0, 0, 0);
    }
    
    public ChannelExport started(int channelsTotal)
    {
        return new ChannelExport(id, guildId, channelId, channelName, includesThreads, requesterId, requesterName, createdEpochSeconds, 
                Status.RUNNING, 0, channelsTotal, 0, 0, 0);
    }
    
    public ChannelExport progressed(int channelsDone, long messageCount, long sizeBytes)
    {
        return new ChannelExport(id, guildId, channelId, channelName, includesThreads, requesterId, requesterName, createdEpochSeconds, 
                status, channelsDone, channelsTotal, messageCount, sizeBytes, unsavedFiles);
    }
    
    public ChannelExport completed(long archiveBytes, int unsavedFiles)
    {
        return new ChannelExport(id, guildId, channelId, channelName, includesThreads, requesterId, requesterName, createdEpochSeconds, 
                Status.COMPLETED, channelsTotal, channelsTotal, messageCount, archiveBytes, unsavedFiles);
    }
    
    public ChannelExport failed()
    {
        return new ChannelExport(id, guildId, channelId, channelName, includesThreads, requesterId, requesterName, createdEpochSeconds, 
                Status.FAILED, channelsDone, channelsTotal, messageCount, 0, unsavedFiles);
    }
    
    public JSONObject toJson()
    {
        return new JSONObject().put("id", id).put("guildId", guildId).put("channelId", channelId).put("channelName", channelName)
                .put("includesThreads", includesThreads).put("requesterId", requesterId).put("requesterName", requesterName)
                .put("createdEpochSeconds", createdEpochSeconds).put("status", status.name())
                .put("channelsDone", channelsDone).put("channelsTotal", channelsTotal).put("messageCount", messageCount)
                .put("sizeBytes", sizeBytes).put("unsavedFiles", unsavedFiles);
    }
    
    public static ChannelExport fromJson(JSONObject json)
    {
        return new ChannelExport(json.getString("id"), json.getLong("guildId"), json.getLong("channelId"), json.getString("channelName"), 
                json.getBoolean("includesThreads"), json.getLong("requesterId"), json.getString("requesterName"), 
                json.getLong("createdEpochSeconds"), Status.valueOf(json.getString("status")), 
                json.getInt("channelsDone"), json.getInt("channelsTotal"), json.getLong("messageCount"), 
                json.getLong("sizeBytes"), json.getInt("unsavedFiles"));
    }
}
