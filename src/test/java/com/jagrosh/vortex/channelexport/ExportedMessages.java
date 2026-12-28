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

import com.jagrosh.vortex.channelexport.ExportedMessage.Attachment;
import com.jagrosh.vortex.channelexport.ExportedMessage.Author;
import com.jagrosh.vortex.channelexport.ExportedMessage.Embed;
import com.jagrosh.vortex.channelexport.ExportedMessage.Reply;
import java.util.List;

/**
 * テストで使う、エクスポートするメッセージの見本。
 */
class ExportedMessages
{
    final static long CREATED_EPOCH_SECONDS = 1_800_000_000L;
    
    static ExportedMessage text(long id, String content)
    {
        return message(id, author("もち"), content, null, List.of(), List.of());
    }
    
    static ExportedMessage reply(long id, long repliedMessageId)
    {
        return message(id, ExportedMessage.REPLY_TYPE, "返信", new Reply(repliedMessageId, "もち", "元のメッセージ"));
    }
    
    /**
     * @return ピン留めの通知のように、本文を持たず、ほかのメッセージを指すだけのメッセージ
     */
    static ExportedMessage pinNotice(long id, long pinnedMessageId)
    {
        return message(id, "CHANNEL_PINNED_ADD", "", new Reply(pinnedMessageId, null, null));
    }
    
    private static ExportedMessage message(long id, String type, String content, Reply reply)
    {
        return new ExportedMessage(id, type, author("もち"), CREATED_EPOCH_SECONDS, ExportedMessage.NOT_EDITED, false, 
                content, content, reply, List.of(), List.of(), List.of(), List.of(), List.of(), null);
    }
    
    static ExportedMessage withAttachment(long id, Attachment attachment)
    {
        return message(id, author("もち"), "", null, List.of(attachment), List.of());
    }
    
    static ExportedMessage withEmbed(long id, Embed embed)
    {
        return message(id, author("もち"), "", null, List.of(), List.of(embed));
    }
    
    static ExportedMessage by(String authorName, String content)
    {
        return message(1L, author(authorName), content, null, List.of(), List.of());
    }
    
    private static Author author(String name)
    {
        return new Author(10L, name, false, new ArchivedFile("https://cdn.discordapp.com/embed/avatars/0.png", null));
    }
    
    private static ExportedMessage message(long id, Author author, String content, Reply reply, List<Attachment> attachments, List<Embed> embeds)
    {
        return new ExportedMessage(id, ExportedMessage.DEFAULT_TYPE, author, CREATED_EPOCH_SECONDS, ExportedMessage.NOT_EDITED, false, 
                content, content, reply, attachments, embeds, List.of(), List.of(), List.of(), null);
    }
}
