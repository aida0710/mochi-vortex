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
package com.jagrosh.vortex.commands.settings;

import com.jagrosh.vortex.custommessage.CustomMessage;
import com.jagrosh.vortex.custommessage.CustomMessageEvent;
import com.jagrosh.vortex.custommessage.CustomMessageService;
import com.jagrosh.vortex.custommessage.MessageTemplate;
import com.jagrosh.vortex.i18n.Language;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.i18n.Messages;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Arrays;
import net.dv8tion.jda.api.entities.MessageEmbed;
import org.junit.Test;
import static org.junit.Assert.*;

public class CustomMessageListingTest
{
    @Test
    public void listOfTheMostMessagesFitsInOneEmbed()
    {
        for(Language language: Language.values())
        {
            Localizer t = new Localizer(new Messages(), language);
            // 名前の最も長いイベントと、最も長い文面で、上限の件数を並べる
            CustomMessageEvent longestName = Arrays.stream(CustomMessageEvent.values())
                    .max(Comparator.comparingInt(event -> CustomMessageListing.eventName(event, t).length())).orElseThrow();
            CustomMessage message = new CustomMessage(longestName, Long.MAX_VALUE, false, new MessageTemplate("\\\\*".repeat(MessageTemplate.MAX_LENGTH / 3)));
            String list = CustomMessageListing.list(Collections.nCopies(CustomMessageService.MAX_MESSAGES, message), t);
            assertTrue(language + ": " + list.length(), list.length() <= MessageEmbed.DESCRIPTION_MAX_LENGTH);
        }
    }
    
    @Test
    public void previewIsOneLineAndCutAtACharacter()
    {
        String preview = CustomMessageListing.preview(new MessageTemplate("`[{time}]`\n" + "😀".repeat(CustomMessageListing.PREVIEW_LENGTH)));
        assertFalse(preview, preview.contains("\n") || preview.contains("`"));
        assertTrue(preview, preview.endsWith("😀…"));
        assertEquals(CustomMessageListing.PREVIEW_LENGTH + 1, preview.codePointCount(0, preview.length()));
    }
    
    @Test
    public void codeBlockIsNotClosedByTheText()
    {
        for(String text: new String[]{"a```b", "````", "``````x``"})
        {
            String block = CustomMessageListing.codeBlock(text);
            assertEquals(block, 2, block.split("```", -1).length - 1);
        }
    }
    
    @Test
    public void singleBackticksAreKeptSoTheTextCanBeCopied()
    {
        assertEquals("```\n`[{time}]` {user}\n```", CustomMessageListing.codeBlock("`[{time}]` {user}"));
    }
    
    @Test
    public void codeBlockOfTheLongestTextFitsInAnEmbed()
    {
        String block = CustomMessageListing.codeBlock("`".repeat(MessageTemplate.MAX_LENGTH));
        assertTrue(String.valueOf(block.length()), block.length() <= MessageEmbed.DESCRIPTION_MAX_LENGTH);
    }
    
    @Test
    public void directMessageIsNamedInsteadOfAChannel()
    {
        Localizer t = new Localizer(new Messages(), Language.JAPANESE);
        CustomMessage direct = new CustomMessage(CustomMessageEvent.MEMBER_JOIN, CustomMessage.NO_CHANNEL, true, new MessageTemplate("{mention}"));
        assertEquals("`1.` サーバーへの参加 → 参加した本人へのDM", CustomMessageListing.summary(1, direct, t));
        CustomMessage inChannel = new CustomMessage(CustomMessageEvent.MEMBER_JOIN, 123L, false, new MessageTemplate("{mention}"));
        assertEquals("`2.` サーバーへの参加 → <#123>", CustomMessageListing.summary(2, inChannel, t));
    }
}
