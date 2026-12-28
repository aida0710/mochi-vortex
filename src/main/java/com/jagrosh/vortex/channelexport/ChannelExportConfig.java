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

import com.typesafe.config.Config;
import java.time.Duration;

/**
 * チャンネルのエクスポートの動かし方。
 *
 * @param enabled         このBotでエクスポートを受け付けるならtrue
 * @param maxArchiveBytes 1回のエクスポートで保存する量の上限。超える分の添付ファイルは保存しない
 * @param maxStoredBytes  全サーバーの保存済みのエクスポートの合計の上限。超えている間は、新しいエクスポートを受け付けない
 * @param retentionDays   作成したエクスポートを残す日数
 */
public record ChannelExportConfig(boolean enabled, long maxArchiveBytes, long maxStoredBytes, int retentionDays)
{
    private final static long BYTES_PER_MEGABYTE = 1024L * 1024L;
    
    public static ChannelExportConfig from(Config config)
    {
        return new ChannelExportConfig(config.getBoolean("channel-export.enabled"),
                config.getLong("channel-export.max-archive-megabytes") * BYTES_PER_MEGABYTE,
                config.getLong("channel-export.max-stored-megabytes") * BYTES_PER_MEGABYTE,
                config.getInt("channel-export.retention-days"));
    }
    
    public long retentionSeconds()
    {
        return Duration.ofDays(retentionDays).toSeconds();
    }
    
    public long maxArchiveMegabytes()
    {
        return maxArchiveBytes / BYTES_PER_MEGABYTE;
    }
}
