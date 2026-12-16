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
package com.jagrosh.vortex.custommessage;

/**
 * イベントが起きたときに送るメッセージ1件の設定。
 *
 * @param channelId     送信先のテキストチャンネル。本人へのDMなら NO_CHANNEL
 * @param directMessage イベントを起こした本人へのDMで送るならtrue
 */
public record CustomMessage(CustomMessageEvent event, long channelId, boolean directMessage, MessageTemplate template)
{
    /** どのチャンネルのIDにも当たらない値 */
    public final static long NO_CHANNEL = 0L;
}
