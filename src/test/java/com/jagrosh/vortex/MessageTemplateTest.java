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
package com.jagrosh.vortex;

import com.jagrosh.vortex.custommessage.CustomMessageEvent;
import com.jagrosh.vortex.custommessage.CustomMessageSender;
import com.jagrosh.vortex.custommessage.MessageTemplate;
import com.jagrosh.vortex.custommessage.TemplateValues;
import com.jagrosh.vortex.custommessage.TemplateVariable;
import com.jagrosh.vortex.i18n.Language;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.i18n.Messages;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.utils.data.DataObject;
import net.dv8tion.jda.api.utils.messages.MessageCreateBuilder;
import org.junit.Test;
import static org.junit.Assert.*;

public class MessageTemplateTest
{
    private final static long USER_ID = 100000000000000001L;
    private final static long ROLE_ID = 300000000000000001L;
    
    private static TemplateValues values()
    {
        return new TemplateValues("不明")
                .putName(TemplateVariable.USER, "mochi")
                .put(TemplateVariable.MENTION, "<@" + USER_ID + ">");
    }
    
    @Test
    public void variablesAreReplacedWithTheirValues()
    {
        assertEquals("ようこそ、<@" + USER_ID + ">さん（mochi）", new MessageTemplate("ようこそ、{mention}さん（{user}）").render(values()));
    }
    
    @Test
    public void variableWithoutAValueBecomesTheUnknownText()
    {
        assertEquals("参加日時: 不明", new MessageTemplate("参加日時: {joined}").render(values()));
    }
    
    @Test
    public void bracesThatAreNotVariablesAreKept()
    {
        assertEquals("{} {笑} {User} $1 \\", new MessageTemplate("{} {笑} {User} $1 \\").render(values()));
    }
    
    @Test
    public void variableInsideANameIsNotExpanded()
    {
        TemplateValues values = new TemplateValues("不明").putName(TemplateVariable.USER, "{server} $1").putName(TemplateVariable.SERVER, "秘密");
        assertEquals("{server} $1", new MessageTemplate("{user}").render(values));
    }
    
    @Test
    public void namesCannotAddFormattingOrMentions()
    {
        String rendered = new MessageTemplate("{display_name}").render(
                new TemplateValues("不明").putName(TemplateVariable.DISPLAY_NAME, "**@everyone** <@&" + ROLE_ID + ">"));
        assertFalse(rendered, rendered.contains("@everyone"));
        assertFalse(rendered, rendered.contains("<@&"));
        assertFalse(rendered, rendered.startsWith("**"));
    }
    
    @Test
    public void onlyMentionsWrittenInTheTemplateNotify()
    {
        TemplateValues values = values().putName(TemplateVariable.DISPLAY_NAME, "@here <@200000000000000002>");
        MessageTemplate plain = new MessageTemplate("{user} {display_name}");
        assertFalse(plain.mentionsEveryone());
        assertEquals(Set.of(), plain.mentionedRoleIds());
        assertEquals(Set.of(), plain.mentionedUserIds(values));
        
        MessageTemplate mentioning = new MessageTemplate("@here <@&" + ROLE_ID + "> {mention} {display_name} <@!400000000000000004>");
        assertTrue(mentioning.mentionsEveryone());
        assertEquals(Set.of(ROLE_ID), mentioning.mentionedRoleIds());
        assertEquals(Set.of(USER_ID, 400000000000000004L), mentioning.mentionedUserIds(values));
    }
    
    @Test
    public void onlyAllowedMentionsAreSentToDiscord()
    {
        DataObject plain = allowedMentions("{user}");
        assertTrue(plain.getArray("parse").isEmpty());
        assertFalse(plain.toString(), plain.hasKey("users") || plain.hasKey("roles"));
        
        DataObject mentioning = allowedMentions("<@&" + ROLE_ID + "> {mention}");
        assertTrue(mentioning.getArray("parse").isEmpty());
        assertEquals(List.of(String.valueOf(ROLE_ID)), mentioning.getArray("roles").toList());
        assertEquals(List.of(String.valueOf(USER_ID)), mentioning.getArray("users").toList());
        
        assertEquals(List.of("everyone"), allowedMentions("@everyone").getArray("parse").toList());
    }
    
    private static DataObject allowedMentions(String template)
    {
        MessageCreateBuilder message = new MessageCreateBuilder().setContent("x");
        CustomMessageSender.allowMentions(message, new MessageTemplate(template), values());
        return message.build().toData().getObject("allowed_mentions");
    }
    
    @Test
    public void longMessageIsCutToTheDiscordLimitWithoutSplittingAnEmoji()
    {
        String rendered = new MessageTemplate("{roles}").render(new TemplateValues("不明").put(TemplateVariable.ROLES, "📥".repeat(1500)));
        assertTrue(rendered.length() <= Message.MAX_CONTENT_LENGTH);
        assertTrue(rendered.endsWith("📥…"));
    }
    
    @Test
    public void variablesOfOtherEventsAndUnknownNamesAreUnusable()
    {
        MessageTemplate template = new MessageTemplate("{user} {roles} {usr} {usr}");
        assertEquals(List.of("{roles}", "{usr}"), template.unusableVariables(CustomMessageEvent.MEMBER_JOIN.variables));
        assertEquals(List.of("{usr}"), template.unusableVariables(CustomMessageEvent.MEMBER_LEAVE.variables));
        assertEquals(List.of("{user}"), new MessageTemplate("{user}{count}").unusableVariables(CustomMessageEvent.MESSAGE_BULK_DELETE.variables));
    }
    
    @Test
    public void initialTemplateOfEveryEventUsesOnlyItsVariablesInEveryLanguage()
    {
        for(Language language: Language.values())
            for(CustomMessageEvent event: CustomMessageEvent.values())
            {
                String initial = new Localizer(new Messages(), language).text("custommessage.initial." + event.key);
                assertTrue(initial, initial.contains("{time}"));
                assertEquals(event.key + " in " + language.code, List.of(), new MessageTemplate(initial).unusableVariables(event.variables));
            }
    }
    
    @Test
    public void everyEventHasItsOwnIdAndKey()
    {
        Set<Object> identifiers = new HashSet<>();
        for(CustomMessageEvent event: CustomMessageEvent.values())
        {
            assertTrue(event.name(), identifiers.add(event.id) && identifiers.add(event.key));
            assertSame(event, CustomMessageEvent.ofId(event.id));
            assertSame(event, CustomMessageEvent.ofKey(event.key));
        }
    }
}
