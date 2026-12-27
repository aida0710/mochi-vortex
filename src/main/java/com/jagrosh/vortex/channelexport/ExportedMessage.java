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

import java.util.List;

/**
 * エクスポートするメッセージ1件。Discordのライブラリの型から切り離してあり、HTMLとJSONはここから作る。
 *
 * @param type               メッセージの種類（MessageType の名前）。通常のメッセージは DEFAULT
 * @param editedEpochSeconds 最後に編集した時刻。編集していなければ NOT_EDITED
 * @param content            書かれたままの本文（メンションは <@ID> の形）
 * @param displayContent     メンションを名前に置き換えた本文
 * @param reply              返信先。ピン留めの通知のように、返信でなくてもほかのメッセージを指すメッセージでは、そのメッセージ。無ければnull
 * @param poll               投票。無ければnull
 */
public record ExportedMessage(long id, String type, Author author, long createdEpochSeconds, long editedEpochSeconds, boolean pinned,
        String content, String displayContent, Reply reply, List<Attachment> attachments, List<Embed> embeds,
        List<Sticker> stickers, List<Reaction> reactions, List<Forwarded> forwarded, Poll poll)
{
    public final static long NOT_EDITED = 0;
    public final static String DEFAULT_TYPE = "DEFAULT";
    public final static String REPLY_TYPE = "INLINE_REPLY";
    // スレッドの先頭に置かれる、スレッドの元になったメッセージを指すメッセージ
    public final static String THREAD_STARTER_TYPE = "THREAD_STARTER_MESSAGE";
    
    public boolean isEdited()
    {
        return editedEpochSeconds != NOT_EDITED;
    }
    
    /**
     * @param name サーバーでの表示名。サーバーにいない人は、アカウントの表示名
     */
    public record Author(long id, String name, boolean bot, ArchivedFile avatar) {}
    
    /**
     * @param contentType MIMEタイプ。Discordが返さなければnull
     * @param description 画像の説明（代替テキスト）。無ければnull
     */
    public record Attachment(long id, String fileName, long sizeBytes, String contentType, boolean spoiler, String description, ArchivedFile file) {}
    
    public record EmbedField(String name, String value) {}
    
    /**
     * 埋め込み。無い項目はnull。
     *
     * @param color     左の線の色（0xRRGGBB）。無ければnull
     * @param image     大きい画像。無ければnull
     * @param thumbnail 小さい画像（動画の埋め込みでは、動画の代わりの静止画）。無ければnull
     */
    public record Embed(String title, String url, String description, String authorName, String footer, Integer color, 
            List<EmbedField> fields, ArchivedFile image, ArchivedFile thumbnail) {}
    
    /**
     * @param image 画像にできない形式（Lottie）のスタンプでは、path がnull
     */
    public record Sticker(long id, String name, ArchivedFile image) {}
    
    /**
     * @param emoji 絵文字そのもの。カスタム絵文字は :名前: の形
     */
    public record Reaction(String emoji, int count) {}
    
    /**
     * @param authorName 返信先を書いた人の名前。返信先が削除されていて分からなければnull
     * @param excerpt    返信先の本文の先頭。分からなければnull
     */
    public record Reply(long messageId, String authorName, String excerpt) {}
    
    /**
     * 転送されたメッセージの中身。
     */
    public record Forwarded(String content, List<Attachment> attachments, List<Embed> embeds) {}
    
    public record PollAnswer(String text, int votes) {}
    
    public record Poll(String question, List<PollAnswer> answers) {}
}
