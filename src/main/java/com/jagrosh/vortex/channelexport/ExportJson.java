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
import com.jagrosh.vortex.channelexport.ExportedMessage.Embed;
import com.jagrosh.vortex.channelexport.ExportedMessage.Forwarded;
import java.time.Instant;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * メッセージを、アーカイブのJSON（ほかのプログラムで読むためのデータ）にする。IDは文字列で書く（64ビットの値を正確に読めない環境があるため）。
 */
public class ExportJson
{
    public static JSONObject channel(ExportedChannel channel)
    {
        return new JSONObject().put("id", Long.toUnsignedString(channel.id())).put("name", channel.name()).put("type", channel.type())
                .put("parentName", orNull(channel.parentName()));
    }
    
    public static JSONObject message(ExportedMessage message)
    {
        JSONObject json = new JSONObject().put("id", Long.toUnsignedString(message.id())).put("type", message.type())
                .put("author", new JSONObject().put("id", Long.toUnsignedString(message.author().id())).put("name", message.author().name())
                        .put("bot", message.author().bot()).put("avatar", file(message.author().avatar())))
                .put("createdAt", Instant.ofEpochSecond(message.createdEpochSeconds()).toString())
                .put("editedAt", message.isEdited() ? Instant.ofEpochSecond(message.editedEpochSeconds()).toString() : JSONObject.NULL)
                .put("pinned", message.pinned()).put("content", message.content())
                .put("attachments", attachments(message.attachments())).put("embeds", embeds(message.embeds()));
        if(message.reply() != null)
            json.put("replyTo", Long.toUnsignedString(message.reply().messageId()));
        JSONArray stickers = new JSONArray();
        message.stickers().forEach(sticker -> stickers.put(new JSONObject().put("id", Long.toUnsignedString(sticker.id()))
                .put("name", sticker.name()).put("image", file(sticker.image()))));
        JSONArray reactions = new JSONArray();
        message.reactions().forEach(reaction -> reactions.put(new JSONObject().put("emoji", reaction.emoji()).put("count", reaction.count())));
        JSONArray forwarded = new JSONArray();
        for(Forwarded snapshot: message.forwarded())
            forwarded.put(new JSONObject().put("content", snapshot.content()).put("attachments", attachments(snapshot.attachments()))
                    .put("embeds", embeds(snapshot.embeds())));
        json.put("stickers", stickers).put("reactions", reactions).put("forwarded", forwarded);
        if(message.poll() != null)
        {
            JSONArray answers = new JSONArray();
            message.poll().answers().forEach(answer -> answers.put(new JSONObject().put("text", orNull(answer.text())).put("votes", answer.votes())));
            json.put("poll", new JSONObject().put("question", orNull(message.poll().question())).put("answers", answers));
        }
        return json;
    }
    
    private static JSONArray attachments(List<Attachment> attachments)
    {
        JSONArray json = new JSONArray();
        for(Attachment attachment: attachments)
            json.put(new JSONObject().put("id", Long.toUnsignedString(attachment.id())).put("fileName", attachment.fileName())
                    .put("sizeBytes", attachment.sizeBytes()).put("contentType", orNull(attachment.contentType()))
                    .put("spoiler", attachment.spoiler()).put("description", orNull(attachment.description()))
                    .put("file", file(attachment.file())));
        return json;
    }
    
    private static JSONArray embeds(List<Embed> embeds)
    {
        JSONArray json = new JSONArray();
        for(Embed embed: embeds)
        {
            JSONArray fields = new JSONArray();
            embed.fields().forEach(field -> fields.put(new JSONObject().put("name", orNull(field.name())).put("value", orNull(field.value()))));
            json.put(new JSONObject().put("title", orNull(embed.title())).put("url", orNull(embed.url()))
                    .put("description", orNull(embed.description())).put("authorName", orNull(embed.authorName()))
                    .put("footer", orNull(embed.footer())).put("color", orNull(embed.color())).put("fields", fields)
                    .put("image", embed.image() == null ? JSONObject.NULL : file(embed.image()))
                    .put("thumbnail", embed.thumbnail() == null ? JSONObject.NULL : file(embed.thumbnail())));
        }
        return json;
    }
    
    /**
     * @return path は、アーカイブの中の保存先。保存していなければnull
     */
    private static JSONObject file(ArchivedFile file)
    {
        return new JSONObject().put("url", file.url()).put("path", orNull(file.path()));
    }
    
    /**
     * 値が無い項目も、キーを省かずに null と書く（JSONObject は、Javaの null を渡すとキーごと消す）。
     */
    private static Object orNull(Object value)
    {
        return value == null ? JSONObject.NULL : value;
    }
}
