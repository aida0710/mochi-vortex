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
import com.jagrosh.vortex.custommessage.MessageTemplate;
import net.dv8tion.jda.api.modals.Modal;
import org.junit.Test;
import static org.junit.Assert.*;

public class CustomMessageModalIdTest
{
    // Discordのスノーフレークで最も長い桁数の値
    private final static long LONGEST_CHANNEL_ID = Long.MAX_VALUE;
    
    @Test
    public void editedMessageIsReadBackFromTheModalId()
    {
        CustomMessage current = message(CustomMessageEvent.DISPLAY_NAME_CHANGE, LONGEST_CHANNEL_ID, "{before} → {after}");
        CustomMessage edited = message(CustomMessageEvent.DISPLAY_NAME_CHANGE, 123L, "{before} → {after}");
        CustomMessageModalId id = CustomMessageModalId.forEdit("custommessage", 30, current, edited);
        String encoded = id.encode();
        assertTrue(encoded, encoded.length() <= Modal.MAX_ID_LENGTH);
        assertTrue(encoded, encoded.startsWith("custommessage:"));
        assertEquals(id, CustomMessageModalId.decode(encoded));
        assertFalse(id.isNew());
    }
    
    @Test
    public void newDirectMessageIsReadBackFromTheModalId()
    {
        CustomMessage draft = new CustomMessage(CustomMessageEvent.MEMBER_JOIN, CustomMessage.NO_CHANNEL, true, new MessageTemplate("{mention}"));
        CustomMessageModalId id = CustomMessageModalId.decode(CustomMessageModalId.forNew("custommessage", draft).encode());
        assertTrue(id.isNew());
        assertTrue(id.directMessage());
        assertEquals(CustomMessageEvent.MEMBER_JOIN, id.event());
    }
    
    @Test
    public void fingerprintChangesWhenTheMessageChanges()
    {
        CustomMessage message = message(CustomMessageEvent.MEMBER_JOIN, 123L, "{user}");
        assertEquals(CustomMessageModalId.fingerprint(message), CustomMessageModalId.fingerprint(message(CustomMessageEvent.MEMBER_JOIN, 123L, "{user}")));
        assertNotEquals(CustomMessageModalId.fingerprint(message), CustomMessageModalId.fingerprint(message(CustomMessageEvent.MEMBER_JOIN, 123L, "{mention}")));
        assertNotEquals(CustomMessageModalId.fingerprint(message), CustomMessageModalId.fingerprint(message(CustomMessageEvent.MEMBER_LEAVE, 123L, "{user}")));
    }
    
    @Test
    public void otherModalIdsAreNotReadAsThisModal()
    {
        assertNull(CustomMessageModalId.decode("custommessage:1:abc:noSuchEvent:1:0"));
        assertNull(CustomMessageModalId.decode("custommessage:one:abc:memberJoin:1:0"));
        assertNull(CustomMessageModalId.decode("custommessage"));
    }
    
    private static CustomMessage message(CustomMessageEvent event, long channelId, String template)
    {
        return new CustomMessage(event, channelId, false, new MessageTemplate(template));
    }
}
