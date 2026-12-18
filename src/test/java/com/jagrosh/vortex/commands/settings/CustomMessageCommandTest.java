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
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.modals.Modal;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class CustomMessageCommandTest
{
    // Discordのチャンネル名の上限
    private final static int MAX_CHANNEL_NAME_LENGTH = 100;
    
    @Test
    public void templateModalIsAcceptedForEveryEventAndLanguage()
    {
        TextChannel channel = mock(TextChannel.class);
        when(channel.getName()).thenReturn("c".repeat(MAX_CHANNEL_NAME_LENGTH));
        Guild guild = mock(Guild.class);
        when(guild.getTextChannelById(anyLong())).thenReturn(channel);
        for(Language language: Language.values())
        {
            Localizer t = new Localizer(new Messages(), language);
            for(CustomMessageEvent event: CustomMessageEvent.values())
            {
                // 保存できる最も長い文面で、変更の画面を開く
                CustomMessage message = new CustomMessage(event, Long.MAX_VALUE, false, new MessageTemplate("x".repeat(MessageTemplate.MAX_LENGTH)));
                CustomMessageModalId id = CustomMessageModalId.forEdit("custommessage", CustomMessageService.MAX_MESSAGES, message, message);
                Modal modal = CustomMessageCommand.templateModal(id, t.text("custommessage.modal.editTitle", CustomMessageService.MAX_MESSAGES), 
                        message, guild, t);
                assertEquals(id.encode(), modal.getId());
            }
        }
    }
}
