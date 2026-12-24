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

import com.jagrosh.vortex.i18n.Language;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.i18n.Messages;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.utils.messages.MessageCreateData;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static com.jagrosh.vortex.forum.ForumStandIn.*;
import static org.junit.Assert.*;

public class ForumPanelTest
{
    // Discordが1つのフォーラムに用意できるタグの数
    private final static int MAX_FORUM_TAGS = 20;
    // Discordが1つのメッセージに付けられるボタンの行の数
    private final static int MAX_ROWS = 5;
    
    private final Localizer japanese = new Localizer(new Messages(), Language.JAPANESE);
    private ForumStandIn discord;
    
    @Before
    public void setUp() throws Exception
    {
        discord = new ForumStandIn("vortex-forum-panel");
    }
    
    @After
    public void close()
    {
        discord.close();
    }
    
    @Test
    public void currentStatusCannotBePressedAgain()
    {
        List<Button> disabled = buttons(panel(SUPPORT).panel(StatusChange.automatic(ANSWERED, null))).stream()
                .filter(Button::isDisabled).collect(Collectors.toList());
        assertEquals(List.of("対応中"), disabled.stream().map(Button::getLabel).collect(Collectors.toList()));
    }
    
    @Test
    public void resolvedPostHasNoUsableResolveButton()
    {
        List<String> disabledIds = buttons(panel(SUPPORT).panel(StatusChange.automatic(RESOLVED, null))).stream()
                .filter(Button::isDisabled).map(Button::getCustomId).collect(Collectors.toList());
        assertEquals(List.of(ForumButtonId.ofStatus(RESOLVED), ForumButtonId.RESOLVE), disabledIds);
    }
    
    @Test
    public void everyTagOfAForumFitsInOneMessage()
    {
        List<ForumStatus> statuses = new ArrayList<>();
        for(long tagId = 1; tagId <= MAX_FORUM_TAGS; tagId++)
        {
            discord.addTag(tagId, "タグ" + tagId);
            statuses.add(new ForumStatus(tagId, ForumButtonStyle.SECONDARY, false, false, false));
        }
        ForumSupport support = SUPPORT.withStatuses(statuses).withFlow(new ForumFlow(1, 2, 3, INACTIVE_DAYS, true));
        MessageCreateData message = panel(support).panel(StatusChange.automatic(1, null));
        assertEquals(MAX_ROWS, message.getComponents().size());
        assertEquals(MAX_FORUM_TAGS + 1, buttons(message).size());
    }
    
    @Test
    public void questionNotifiesOnlyThePoster()
    {
        MessageCreateData question = panel(SUPPORT).question(POSTER_ID);
        assertTrue(question.getContent(), question.getContent().startsWith("<@" + POSTER_ID + ">"));
        assertTrue(question.getAllowedMentions().isEmpty());
        assertEquals(Set.of(Long.toString(POSTER_ID)), question.getMentionedUsers());
    }
    
    private ForumPanel panel(ForumSupport support)
    {
        return new ForumPanel(discord.forum, support, japanese);
    }
    
    private static List<Button> buttons(MessageCreateData message)
    {
        return message.getComponentTree().findAll(Button.class);
    }
}
