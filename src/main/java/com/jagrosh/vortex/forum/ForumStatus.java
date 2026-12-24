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
 * 対応のステータスとして使うタグと、投稿に付けるボタン。ボタンの文字にはタグの名前を使う。
 *
 * @param requiresReason ボタンを押したときに、理由の入力を求めるならtrue
 * @param notifies       投稿がこのステータスになったときに、通知先のチャンネルへ知らせるならtrue
 * @param closes         投稿がこのステータスになったときに、投稿を閉じる（アーカイブする）ならtrue
 */
public record ForumStatus(long tagId, ForumButtonStyle buttonStyle, boolean requiresReason, boolean notifies, boolean closes) {}
