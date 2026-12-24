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
 * 投稿のステータスの変更。
 *
 * @param statusTagId 変えたあとのステータス
 * @param changedBy   誰が、または何が変えたか（操作パネルと通知に出す文）。出さないならnull
 * @param reason      入力された理由。無ければnull
 */
public record StatusChange(long statusTagId, String changedBy, String reason)
{
    public static StatusChange automatic(long statusTagId, String cause)
    {
        return new StatusChange(statusTagId, cause, null);
    }
}
