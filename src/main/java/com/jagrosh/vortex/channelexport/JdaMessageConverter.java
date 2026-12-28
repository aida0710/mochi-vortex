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
import com.jagrosh.vortex.channelexport.ExportedMessage.EmbedField;
import com.jagrosh.vortex.channelexport.ExportedMessage.Forwarded;
import com.jagrosh.vortex.channelexport.ExportedMessage.Poll;
import com.jagrosh.vortex.channelexport.ExportedMessage.PollAnswer;
import com.jagrosh.vortex.channelexport.ExportedMessage.Reaction;
import com.jagrosh.vortex.channelexport.ExportedMessage.Reply;
import com.jagrosh.vortex.channelexport.ExportedMessage.Sticker;
import java.util.List;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.MessageReference;
import net.dv8tion.jda.api.entities.MessageReference.MessageReferenceType;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.entities.emoji.EmojiUnion;
import net.dv8tion.jda.api.entities.messages.MessagePoll;
import net.dv8tion.jda.api.entities.sticker.Sticker.StickerFormat;
import net.dv8tion.jda.api.entities.sticker.StickerItem;
import net.dv8tion.jda.api.utils.ImageProxy;

/**
 * Discordから取得したメッセージを、エクスポート用の形に変える。メッセージに付いているファイルは、このときに保存する。
 */
public class JdaMessageConverter
{
    // 保存するアバターの大きさ。一覧では小さく表示するだけなので、元の大きさでは保存しない
    private final static int AVATAR_PIXELS = 64;
    // 返信先として表示する本文の長さ
    private final static int REPLY_EXCERPT_LENGTH = 80;
    
    private final MediaSaver media;
    
    public JdaMessageConverter(MediaSaver media)
    {
        this.media = media;
    }
    
    public ExportedMessage convert(Message message)
    {
        return new ExportedMessage(message.getIdLong(), message.getType().name(), author(message), 
                message.getTimeCreated().toEpochSecond(), 
                message.getTimeEdited() == null ? ExportedMessage.NOT_EDITED : message.getTimeEdited().toEpochSecond(), 
                message.isPinned(), message.getContentRaw(), message.getContentDisplay(), reply(message), 
                attachments(message.getAttachments()), embeds(message.getEmbeds()), 
                message.getStickers().stream().map(this::sticker).toList(), 
                message.getReactions().stream().map(reaction -> new Reaction(emojiText(reaction.getEmoji()), reaction.getCount())).toList(), 
                message.getMessageSnapshots().stream()
                        .map(snapshot -> new Forwarded(snapshot.getContentRaw(), attachments(snapshot.getAttachments()), embeds(snapshot.getEmbeds())))
                        .toList(), 
                poll(message.getPoll()));
    }
    
    private Author author(Message message)
    {
        User user = message.getAuthor();
        // 退出した人と、Webhookの投稿には、サーバーのメンバーとしての情報が無い
        Member member = message.getMember();
        ImageProxy avatar = member == null ? user.getEffectiveAvatar() : member.getEffectiveAvatar();
        return new Author(user.getIdLong(), member == null ? user.getEffectiveName() : member.getEffectiveName(), user.isBot(), 
                media.save(RemoteFile.named(avatar.getUrl(AVATAR_PIXELS), RemoteFile.AVATAR_DIRECTORY)));
    }
    
    private static Reply reply(Message message)
    {
        MessageReference reference = message.getMessageReference();
        if(reference == null || reference.getType() != MessageReferenceType.DEFAULT)
            return null;
        Message referenced = message.getReferencedMessage();
        if(referenced == null)
            return new Reply(reference.getMessageIdLong(), null, null);
        String content = referenced.getContentDisplay();
        return new Reply(reference.getMessageIdLong(), referenced.getAuthor().getEffectiveName(), 
                content.length() <= REPLY_EXCERPT_LENGTH ? content : content.substring(0, REPLY_EXCERPT_LENGTH) + "…");
    }
    
    private List<Attachment> attachments(List<Message.Attachment> attachments)
    {
        return attachments.stream()
                .map(attachment -> new Attachment(attachment.getIdLong(), attachment.getFileName(), attachment.getSize(), attachment.getContentType(), 
                        attachment.isSpoiler(), attachment.getDescription(), 
                        media.save(new RemoteFile(attachment.getUrl(), RemoteFile.ATTACHMENT_DIRECTORY, attachment.getFileName(), attachment.getSize()))))
                .toList();
    }
    
    private List<Embed> embeds(List<MessageEmbed> embeds)
    {
        return embeds.stream()
                .map(embed -> new Embed(embed.getTitle(), embed.getUrl(), embed.getDescription(), 
                        embed.getAuthor() == null ? null : embed.getAuthor().getName(), 
                        embed.getFooter() == null ? null : embed.getFooter().getText(), 
                        embed.getColor() == null ? null : embed.getColor().getRGB() & 0xFFFFFF, 
                        embed.getFields().stream().map(field -> new EmbedField(field.getName(), field.getValue())).toList(), 
                        embed.getImage() == null ? null : embedImage(embed.getImage().getProxyUrl()), 
                        embed.getThumbnail() == null ? null : embedImage(embed.getThumbnail().getProxyUrl())))
                .toList();
    }
    
    /**
     * @param proxyUrl Discordが外部の画像を中継するURL。元のサイトには接続しない
     */
    private ArchivedFile embedImage(String proxyUrl)
    {
        return proxyUrl == null ? null : media.save(RemoteFile.named(proxyUrl, RemoteFile.ATTACHMENT_DIRECTORY));
    }
    
    private Sticker sticker(StickerItem sticker)
    {
        // Lottieのスタンプは画像ではなく、アニメーションの定義（JSON）なので保存しない
        ArchivedFile image = sticker.getFormatType() == StickerFormat.LOTTIE 
                ? new ArchivedFile(sticker.getIconUrl(), null) 
                : media.save(RemoteFile.named(sticker.getIconUrl(), RemoteFile.ATTACHMENT_DIRECTORY));
        return new Sticker(sticker.getIdLong(), sticker.getName(), image);
    }
    
    private static String emojiText(EmojiUnion emoji)
    {
        return emoji.getType() == Emoji.Type.CUSTOM ? ":" + emoji.getName() + ":" : emoji.getName();
    }
    
    private static Poll poll(MessagePoll poll)
    {
        if(poll == null)
            return null;
        return new Poll(poll.getQuestion().getText(), 
                poll.getAnswers().stream().map(answer -> new PollAnswer(answer.getText(), answer.getVotes())).toList());
    }
}
