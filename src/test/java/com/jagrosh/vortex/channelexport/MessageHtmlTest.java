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
import com.jagrosh.vortex.i18n.Language;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.i18n.Messages;
import java.time.ZoneId;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class MessageHtmlTest
{
    private final static MessageHtml HTML = new MessageHtml(new ExportLabels(new Localizer(new Messages(), Language.JAPANESE)), ZoneId.of("Asia/Tokyo"));
    
    @Test
    public void textWrittenByMembersIsShownAsTextAndNotAsHtml()
    {
        String html = HTML.render(ExportedMessages.by("<b>名前</b>", "<script>alert(1)</script> & \"引用\""), null);
        assertFalse(html, html.contains("<script>"));
        assertFalse(html, html.contains("<b>"));
        assertTrue(html, html.contains("&lt;script&gt;alert(1)&lt;/script&gt; &amp; &quot;引用&quot;"));
        assertTrue(html, html.contains("&lt;b&gt;名前&lt;/b&gt;"));
    }
    
    @Test
    public void onlyHttpUrlsInTheTextBecomeLinks()
    {
        String html = HTML.render(ExportedMessages.text(1L, "https://example.com/a?b=1&c=2 と javascript:alert(1)"), null);
        assertTrue(html, html.contains("<a href=\"https://example.com/a?b=1&amp;c=2\""));
        assertFalse(html, html.contains("href=\"javascript"));
    }
    
    @Test
    public void aSavedImageIsShownFromTheArchive()
    {
        Attachment image = new Attachment(5L, "猫.png", 2048, "image/png", false, null, 
                new ArchivedFile("https://cdn.discordapp.com/attachments/1/5/cat.png", "media/abc-_.png"));
        String html = HTML.render(ExportedMessages.withAttachment(1L, image), null);
        assertTrue(html, html.contains("<img class=\"media\" src=\"../media/abc-_.png\" alt=\"猫.png\""));
    }
    
    @Test
    public void aFileThatWasNotSavedIsListedWithoutALink()
    {
        Attachment unsaved = new Attachment(5L, "\"><img src=x>.zip", 3 * 1024 * 1024, "application/zip", false, null, 
                new ArchivedFile("https://cdn.discordapp.com/attachments/1/5/big.zip", null));
        String html = HTML.render(ExportedMessages.withAttachment(1L, unsaved), null);
        assertTrue(html, html.contains("&quot;&gt;&lt;img src=x&gt;.zip"));
        assertTrue(html, html.contains("3.0 MB 保存されていません"));
        assertFalse(html, html.contains("big.zip"));
        assertFalse(html, html.contains("<img src=x>"));
    }
    
    @Test
    public void anImageSavedUnderATextNameIsNotShownAsAnImage()
    {
        // SVGはスクリプトを含められるので、保存するときにテキストの名前に変えてある
        Attachment svg = new Attachment(5L, "図.svg", 100, "image/svg+xml", false, null, 
                new ArchivedFile("https://cdn.discordapp.com/attachments/1/5/a.svg", "media/abc-_.svg.txt"));
        String html = HTML.render(ExportedMessages.withAttachment(1L, svg), null);
        assertFalse(html, html.contains("<img class=\"media\""));
        assertTrue(html, html.contains("<a href=\"../media/abc-_.svg.txt\">図.svg</a>"));
    }
    
    @Test
    public void anEmbedTitleLinksOnlyToHttpUrls()
    {
        Embed unsafe = new Embed("タイトル", "javascript:alert(1)", null, null, null, null, List.of(), null, null);
        Embed safe = new Embed("タイトル", "https://example.com/", null, null, null, 0xFF8800, List.of(), null, null);
        assertFalse(HTML.render(ExportedMessages.withEmbed(1L, unsafe), null).contains("href"));
        String html = HTML.render(ExportedMessages.withEmbed(1L, safe), null);
        assertTrue(html, html.contains("<a href=\"https://example.com/\""));
        assertTrue(html, html.contains("border-left-color:#ff8800"));
    }
    
    @Test
    public void aReplyShowsWhatItRepliesToButAPinNoticeDoesNot()
    {
        String reply = HTML.render(ExportedMessages.reply(2L, 1L), "200-0001.html#m1");
        assertTrue(reply, reply.contains("返信先: <a class=\"author\" href=\"200-0001.html#m1\">もち</a> 元のメッセージ"));
        
        // ピン留めの通知は、ピン留めしたメッセージを指すが、返信ではない
        String pinNotice = HTML.render(ExportedMessages.pinNotice(3L, 1L), "200-0001.html#m1");
        assertFalse(pinNotice, pinNotice.contains("返信先"));
        assertTrue(pinNotice, pinNotice.contains("メッセージをピン留めしました。"));
    }
    
    @Test
    public void theTimeIsWrittenInTheGivenTimezone()
    {
        // 1,800,000,000秒 = 2027-01-15 08:00 UTC
        assertTrue(HTML.render(ExportedMessages.text(1L, "時刻"), null).contains(">2027-01-15 17:00</time>"));
    }
}
