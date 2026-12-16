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

import com.jagrosh.vortex.config.InvalidSettingException;
import com.jagrosh.vortex.custommessage.CustomMessage;
import com.jagrosh.vortex.custommessage.CustomMessageEvent;
import com.jagrosh.vortex.custommessage.CustomMessageService;
import com.jagrosh.vortex.custommessage.MessageTemplate;
import com.jagrosh.vortex.database.Database;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.SelfMember;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

public class CustomMessageServiceTest
{
    private final static long CHANNEL_ID = 200000000000000001L;
    private final static long DELETED_CHANNEL_ID = 200000000000000009L;
    private final static long ROLE_ID = 300000000000000001L;
    private final static long MENTIONABLE_ROLE_ID = 300000000000000002L;
    
    private final Member editor = memberWith(Set.of(Permission.VIEW_CHANNEL));
    private final Member editorWhoCanMention = memberWith(Set.of(Permission.VIEW_CHANNEL, Permission.MESSAGE_MENTION_EVERYONE));
    private final Guild guild = guild();
    private Database database;
    private CustomMessageService service;
    
    @Before
    public void openDatabase() throws Exception
    {
        database = new Database("mem:vortex-custom-messages", "sa", "");
        service = new CustomMessageService(database.customMessages, database.toggles);
    }
    
    @After
    public void closeDatabase()
    {
        database.shutdown();
    }
    
    @Test
    public void severalMessagesOfOneEventAreKeptInOrder()
    {
        List<CustomMessage> messages = List.of(join("ようこそ、{mention}さん！\n📥"), message(CustomMessageEvent.MEMBER_LEAVE, "{user} {roles}"), join("{user}"));
        service.replaceMessages(guild, editor, messages);
        assertEquals(messages, service.messages(guild));
        
        service.replaceMessages(guild, editor, messages.subList(1, 3));
        assertEquals(messages.subList(1, 3), service.messages(guild));
        service.replaceMessages(guild, editor, List.of());
        assertEquals(List.of(), service.messages(guild));
    }
    
    @Test
    public void joinMessagesAreSentInRaidModeUnlessPaused()
    {
        assertFalse(service.pausesJoinMessagesInRaid(guild));
        service.setPausesJoinMessagesInRaid(guild, true);
        assertTrue(service.pausesJoinMessagesInRaid(guild));
        service.setPausesJoinMessagesInRaid(guild, false);
        assertFalse(service.pausesJoinMessagesInRaid(guild));
    }
    
    @Test
    public void longestTemplateCanBeSaved()
    {
        List<CustomMessage> messages = List.of(join("あ".repeat(MessageTemplate.MAX_LENGTH)));
        service.replaceMessages(guild, editor, messages);
        assertEquals(messages, service.messages(guild));
    }
    
    @Test
    public void invalidMessageIsRejectedAndNothingIsSaved()
    {
        List<CustomMessage> saved = List.of(join("{user}"));
        service.replaceMessages(guild, editor, saved);
        for(CustomMessage invalid: List.of(join(" "), join("{roles}"), join("a".repeat(MessageTemplate.MAX_LENGTH + 1)), 
                new CustomMessage(CustomMessageEvent.MEMBER_JOIN, DELETED_CHANNEL_ID, false, new MessageTemplate("{user}"))))
            assertRejected(editor, List.of(join("{server}"), invalid));
        assertRejected(editor, Collections.nCopies(CustomMessageService.MAX_MESSAGES + 1, join("{user}")));
        assertEquals(saved, service.messages(guild));
    }
    
    @Test
    public void directMessageIsOnlyAllowedWhenAMemberJoins()
    {
        List<CustomMessage> messages = List.of(direct(CustomMessageEvent.MEMBER_JOIN), join("{user}"));
        service.replaceMessages(guild, editor, messages);
        assertEquals(messages, service.messages(guild));
        assertRejected(editor, List.of(direct(CustomMessageEvent.MEMBER_LEAVE)));
    }
    
    private static CustomMessage direct(CustomMessageEvent event)
    {
        return new CustomMessage(event, CustomMessage.NO_CHANNEL, true, new MessageTemplate("{server}へようこそ"));
    }
    
    @Test
    public void channelTheEditorCannotSeeIsRejected()
    {
        assertRejected(memberWith(Set.of()), List.of(join("{user}")));
    }
    
    @Test
    public void editorCannotMakeTheBotMentionWhatTheyCannotMention()
    {
        for(String restricted: List.of("@everyone", "@here", "<@&" + ROLE_ID + ">"))
        {
            assertRejected(editor, List.of(join(restricted)));
            service.replaceMessages(guild, editorWhoCanMention, List.of(join(restricted)));
            // 既に登録されているものは、権限の無い人がほかの登録を足すときも残せる
            service.replaceMessages(guild, editor, List.of(join(restricted), join("{user}")));
            assertRejected(editor, List.of(join(restricted), join(restricted)));
            service.replaceMessages(guild, editor, List.of());
        }
        service.replaceMessages(guild, editor, List.of(join("{mention} <@&" + MENTIONABLE_ROLE_ID + ">")));
    }
    
    private void assertRejected(Member editor, List<CustomMessage> messages)
    {
        assertThrows(InvalidSettingException.class, () -> service.replaceMessages(guild, editor, messages));
    }
    
    private static CustomMessage join(String template)
    {
        return message(CustomMessageEvent.MEMBER_JOIN, template);
    }
    
    private static CustomMessage message(CustomMessageEvent event, String template)
    {
        return new CustomMessage(event, CHANNEL_ID, false, new MessageTemplate(template));
    }
    
    // ---- 検証と保存に使うメソッドだけを答える、Discordの代わり
    
    private static Guild guild()
    {
        TextChannel channel = stub(TextChannel.class, Map.of("getName", args -> "welcome"));
        Role role = stub(Role.class, Map.of("isMentionable", args -> false));
        Role mentionableRole = stub(Role.class, Map.of("isMentionable", args -> true));
        SelfMember bot = stub(SelfMember.class, Map.of("hasPermission", args -> true));
        return stub(Guild.class, Map.of(
                "getIdLong", args -> 1234L,
                "getSelfMember", args -> bot,
                "getTextChannelById", args -> args[0].equals(CHANNEL_ID) ? channel : null,
                "getRoleById", args -> args[0].equals(ROLE_ID) ? role : args[0].equals(MENTIONABLE_ROLE_ID) ? mentionableRole : null));
    }
    
    private static Member memberWith(Set<Permission> permissions)
    {
        return stub(Member.class, Map.of("hasPermission", args -> permissions.containsAll(List.of((Permission[])args[1]))));
    }
    
    private static <T> T stub(Class<T> type, Map<String, Function<Object[], Object>> answers)
    {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> 
        {
            if(!answers.containsKey(method.getName()))
                throw new UnsupportedOperationException(method.getName());
            return answers.get(method.getName()).apply(args);
        }));
    }
}
