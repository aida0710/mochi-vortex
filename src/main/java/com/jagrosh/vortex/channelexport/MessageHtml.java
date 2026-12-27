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
import com.jagrosh.vortex.channelexport.ExportedMessage.EmbedField;
import com.jagrosh.vortex.channelexport.ExportedMessage.Forwarded;
import com.jagrosh.vortex.channelexport.ExportedMessage.Poll;
import com.jagrosh.vortex.channelexport.ExportedMessage.PollAnswer;
import com.jagrosh.vortex.channelexport.ExportedMessage.Reaction;
import com.jagrosh.vortex.channelexport.ExportedMessage.Reply;
import com.jagrosh.vortex.channelexport.ExportedMessage.Sticker;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import static com.jagrosh.vortex.channelexport.ArchiveHtml.escape;
import static com.jagrosh.vortex.channelexport.ArchiveHtml.escapeAndLink;

/**
 * メッセージ1件を、アーカイブのページに並べるHTMLにする。
 */
public class MessageHtml
{
    // ページ（pages/ の中）から見た、アーカイブの一番上のディレクトリ
    private final static String ARCHIVE_ROOT = "../";
    private final static Set<String> IMAGE_EXTENSIONS = Set.of("png", "jpg", "jpeg", "gif", "webp", "avif");
    private final static Set<String> VIDEO_EXTENSIONS = Set.of("mp4", "webm", "mov");
    private final static Set<String> AUDIO_EXTENSIONS = Set.of("mp3", "ogg", "wav", "m4a", "flac");
    private final static long BYTES_PER_KILOBYTE = 1024;
    
    private final ExportLabels labels;
    private final DateTimeFormatter timeFormat;
    
    /**
     * @param zone 投稿の日時を書くタイムゾーン
     */
    public MessageHtml(ExportLabels labels, ZoneId zone)
    {
        this.labels = labels;
        this.timeFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(zone);
    }
    
    public String formatTime(long epochSeconds)
    {
        return timeFormat.format(Instant.ofEpochSecond(epochSeconds));
    }
    
    /**
     * @param replyHref 返信先のメッセージへのリンク先。返信先がこのアーカイブに無ければnull
     */
    public String render(ExportedMessage message, String replyHref)
    {
        StringBuilder html = new StringBuilder();
        html.append("<article class=\"message\" id=\"").append(anchorOf(message.id())).append("\">\n");
        html.append(message.author().avatar().isSaved() 
                ? "<img class=\"avatar\" src=\"" + source(message.author().avatar()) + "\" alt=\"\" loading=\"lazy\">" 
                : "<div class=\"avatar\"></div>");
        html.append("\n<div class=\"message-body\">\n");
        appendHeader(html, message);
        String systemMessage = labels.systemMessage(message.type());
        // 指しているメッセージを見せるのは、返信と、スレッドの元のメッセージだけ（ピン留めの通知などは、Discordが相手の内容を返さない）
        if(message.reply() != null && message.type().equals(ExportedMessage.REPLY_TYPE))
            appendReferencedMessage(html, labels.replyTo(), message.reply(), replyHref);
        else if(message.reply() != null && message.type().equals(ExportedMessage.THREAD_STARTER_TYPE))
            appendReferencedMessage(html, systemMessage, message.reply(), replyHref);
        else if(systemMessage != null)
            html.append("<div class=\"system\">").append(escape(systemMessage)).append("</div>\n");
        appendContent(html, message.displayContent());
        for(Forwarded forwarded: message.forwarded())
        {
            html.append("<blockquote class=\"forwarded\"><div class=\"note\">").append(escape(labels.forwarded())).append("</div>\n");
            appendContent(html, forwarded.content());
            appendAttachments(html, forwarded.attachments());
            forwarded.embeds().forEach(embed -> appendEmbed(html, embed));
            html.append("</blockquote>\n");
        }
        appendAttachments(html, message.attachments());
        message.embeds().forEach(embed -> appendEmbed(html, embed));
        message.stickers().forEach(sticker -> appendSticker(html, sticker));
        if(message.poll() != null)
            appendPoll(html, message.poll());
        appendReactions(html, message.reactions());
        return html.append("</div>\n</article>\n").toString();
    }
    
    /**
     * @return ページの中で、そのメッセージを指す名前（リンクの # の後ろ）
     */
    public static String anchorOf(long messageId)
    {
        return "m" + Long.toUnsignedString(messageId);
    }
    
    private void appendHeader(StringBuilder html, ExportedMessage message)
    {
        html.append("<div class=\"message-header\"><span class=\"author\">").append(escape(message.author().name())).append("</span>");
        if(message.author().bot())
            html.append("<span class=\"badge\">").append(escape(labels.bot())).append("</span>");
        html.append("<time datetime=\"").append(Instant.ofEpochSecond(message.createdEpochSeconds())).append("\">")
                .append(formatTime(message.createdEpochSeconds())).append("</time>");
        if(message.isEdited())
            html.append("<span class=\"note\">").append(escape(labels.edited())).append("</span>");
        if(message.pinned())
            html.append("<span class=\"note\">").append(escape(labels.pinned())).append("</span>");
        html.append("</div>\n");
    }
    
    /**
     * @param label 「返信先:」のような、指しているメッセージの前に書く見出し
     */
    private void appendReferencedMessage(StringBuilder html, String label, Reply referenced, String href)
    {
        String author = referenced.authorName() == null ? labels.deletedMessage() : referenced.authorName();
        html.append("<div class=\"reply\">").append(escape(label)).append(" ");
        if(href == null)
            html.append("<span class=\"author\">").append(escape(author)).append("</span>");
        else
            html.append("<a class=\"author\" href=\"").append(escape(href)).append("\">").append(escape(author)).append("</a>");
        if(referenced.excerpt() != null)
            html.append(" ").append(escape(referenced.excerpt()));
        html.append("</div>\n");
    }
    
    private static void appendContent(StringBuilder html, String content)
    {
        if(!content.isEmpty())
            html.append("<div class=\"content\">").append(escapeAndLink(content)).append("</div>\n");
    }
    
    private void appendAttachments(StringBuilder html, List<Attachment> attachments)
    {
        for(Attachment attachment: attachments)
        {
            String media = attachment.file().isSaved() ? savedAttachment(attachment) : unsavedFile(attachment.fileName(), attachment.sizeBytes());
            html.append(attachment.spoiler() && attachment.file().isSaved() 
                    ? "<details class=\"spoiler\"><summary>" + escape(labels.spoiler()) + "</summary>" + media + "</details>" 
                    : media).append("\n");
        }
    }
    
    private String savedAttachment(Attachment attachment)
    {
        String source = source(attachment.file());
        String name = escape(attachment.fileName());
        return switch(MediaKind.of(attachment))
        {
            case IMAGE -> "<a href=\"" + source + "\"><img class=\"media\" src=\"" + source + "\" alt=\"" 
                    + escape(attachment.description() == null ? attachment.fileName() : attachment.description()) + "\" loading=\"lazy\"></a>";
            case VIDEO -> "<video class=\"media\" src=\"" + source + "\" controls preload=\"none\"></video>";
            case AUDIO -> "<div class=\"file\">" + name + "<audio src=\"" + source + "\" controls preload=\"none\"></audio></div>";
            case OTHER -> "<div class=\"file\"><a href=\"" + source + "\">" + name + "</a> <span class=\"note\">" + formatSize(attachment.sizeBytes()) + "</span></div>";
        };
    }
    
    private String unsavedFile(String fileName, long sizeBytes)
    {
        return "<div class=\"file\">" + escape(fileName) + " <span class=\"note\">" + formatSize(sizeBytes) + " " + escape(labels.notSaved()) + "</span></div>";
    }
    
    /**
     * 添付ファイルの表示のしかた。
     */
    private enum MediaKind
    {
        IMAGE, VIDEO, AUDIO, OTHER;
        
        private static MediaKind of(Attachment attachment)
        {
            // 保存するときにテキストの名前に変えた形式（SVGなど）は、画像として表示しない
            String extension = ArchiveFileNames.extensionOf(attachment.file().path());
            if(IMAGE_EXTENSIONS.contains(extension))
                return IMAGE;
            if(VIDEO_EXTENSIONS.contains(extension))
                return VIDEO;
            return AUDIO_EXTENSIONS.contains(extension) ? AUDIO : OTHER;
        }
    }
    
    private void appendEmbed(StringBuilder html, Embed embed)
    {
        html.append("<div class=\"embed\"");
        if(embed.color() != null)
            html.append(" style=\"border-left-color:#").append(String.format("%06x", embed.color())).append("\"");
        html.append(">\n");
        if(embed.authorName() != null)
            html.append("<div class=\"note\">").append(escape(embed.authorName())).append("</div>\n");
        if(embed.title() != null)
            html.append("<div class=\"embed-title\">")
                    .append(ArchiveHtml.isHttpUrl(embed.url()) ? ArchiveHtml.link(embed.url(), embed.title()) : escape(embed.title()))
                    .append("</div>\n");
        else if(ArchiveHtml.isHttpUrl(embed.url()) && embed.description() == null)
            html.append("<div class=\"embed-title\">").append(ArchiveHtml.link(embed.url(), embed.url())).append("</div>\n");
        if(embed.description() != null)
            appendContent(html, embed.description());
        for(EmbedField field: embed.fields())
            html.append("<div class=\"embed-field\"><div class=\"embed-field-name\">").append(escape(field.name() == null ? "" : field.name()))
                    .append("</div><div class=\"content\">").append(escapeAndLink(field.value() == null ? "" : field.value())).append("</div></div>\n");
        appendEmbedImage(html, embed.image(), "media");
        appendEmbedImage(html, embed.thumbnail(), "thumbnail");
        if(embed.footer() != null)
            html.append("<div class=\"note\">").append(escape(embed.footer())).append("</div>\n");
        html.append("</div>\n");
    }
    
    private static void appendEmbedImage(StringBuilder html, ArchivedFile image, String cssClass)
    {
        if(image != null && image.isSaved())
            html.append("<a href=\"").append(source(image)).append("\"><img class=\"").append(cssClass).append("\" src=\"").append(source(image))
                    .append("\" alt=\"\" loading=\"lazy\"></a>\n");
    }
    
    private void appendSticker(StringBuilder html, Sticker sticker)
    {
        if(sticker.image().isSaved())
            html.append("<img class=\"sticker\" src=\"").append(source(sticker.image())).append("\" alt=\"").append(escape(sticker.name()))
                    .append("\" loading=\"lazy\">\n");
        else
            html.append("<div class=\"file\">").append(escape(labels.sticker())).append(": ").append(escape(sticker.name())).append("</div>\n");
    }
    
    private void appendPoll(StringBuilder html, Poll poll)
    {
        html.append("<div class=\"embed\"><div class=\"note\">").append(escape(labels.poll())).append("</div><div class=\"embed-title\">")
                .append(escape(poll.question() == null ? "" : poll.question())).append("</div><ul>\n");
        for(PollAnswer answer: poll.answers())
            html.append("<li>").append(escape(answer.text() == null ? "" : answer.text())).append(" <span class=\"note\">")
                    .append(escape(labels.votes(answer.votes()))).append("</span></li>\n");
        html.append("</ul></div>\n");
    }
    
    private static void appendReactions(StringBuilder html, List<Reaction> reactions)
    {
        if(reactions.isEmpty())
            return;
        html.append("<div class=\"reactions\">");
        for(Reaction reaction: reactions)
            html.append("<span class=\"reaction\">").append(escape(reaction.emoji())).append(" ").append(reaction.count()).append("</span>");
        html.append("</div>\n");
    }
    
    /**
     * @return ページから見た、保存済みのファイルの場所（属性に書ける形にエスケープ済み）
     */
    private static String source(ArchivedFile file)
    {
        return escape(ARCHIVE_ROOT + file.path());
    }
    
    private static String formatSize(long bytes)
    {
        if(bytes < BYTES_PER_KILOBYTE)
            return bytes + " B";
        long kilobytes = bytes / BYTES_PER_KILOBYTE;
        return kilobytes < BYTES_PER_KILOBYTE ? kilobytes + " KB" : String.format(Locale.ROOT, "%.1f MB", kilobytes / (double) BYTES_PER_KILOBYTE);
    }
}
