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
package com.jagrosh.vortex.automod;

import com.jagrosh.vortex.Listener;
import com.jagrosh.vortex.config.SpamRuleSetting;
import com.typesafe.config.ConfigFactory;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/**
 * スレッド名の違反と、そのスレッドの中のメッセージの違反が、それぞれ処理されること。
 */
public class AutoModThreadNameTest
{
    private final static long THREAD_ID = 200000000000000001L;
    private final static String VIOLATION = "無料配布 scam.example";
    
    private GuildStandIn discord;
    private Member sender;
    private Member other;
    private ThreadChannel thread;
    private AutoMod automod;
    
    @Before
    public void setUp() throws Exception
    {
        discord = new GuildStandIn("vortex-automod-thread-name");
        sender = discord.member(300000000000000001L);
        other = discord.member(300000000000000002L);
        thread = discord.thread(THREAD_ID, VIOLATION);
        discord.database.filters.addFilter(discord.guild, Filter.parseFilter("詐欺", 2, "*scam.example*"));
        automod = new AutoMod(discord.vortex, ConfigFactory.parseString("link-proxy = \"\""));
    }
    
    @After
    public void tearDown()
    {
        discord.close();
    }
    
    @Test
    public void messagesAreInspectedAfterTheThreadWasRenamedToAViolation()
    {
        automod.checkRenamedThread(thread, sender, () -> {});
        verifyStrikesGiven(1);
        assertDeletedAndStruck(discord.messageIn(thread, sender, VIOLATION), 2);
        assertDeletedAndStruck(discord.messageIn(thread, other, VIOLATION), 3);
    }
    
    @Test
    public void newThreadIsStruckOnceWhenBothItsNameAndItsFirstMessageViolate()
    {
        Runnable onViolation = mock(Runnable.class);
        automod.checkNewThreadName(thread, sender, onViolation);
        verify(onViolation).run();
        Message firstMessage = discord.messageIn(thread, sender, VIOLATION);
        automod.performAutomod(firstMessage, false);
        verify(firstMessage).delete();
        verifyStrikesGiven(1);
    }
    
    @Test
    public void messagesAreInspectedInAViolatingNewThreadThatCouldNotBeDeleted()
    {
        automod.checkNewThreadName(thread, sender, () -> {});
        automod.performAutomod(discord.messageIn(thread, sender, VIOLATION), false);
        verifyStrikesGiven(1);
        assertDeletedAndStruck(discord.messageIn(thread, sender, VIOLATION), 2);
        assertDeletedAndStruck(discord.messageIn(thread, other, VIOLATION), 3);
    }
    
    @Test
    public void renameIsStruckOnceEvenThoughItsNoticeRepeatsTheName()
    {
        automod.performAutomod(discord.renameNoticeIn(thread, sender), false);
        automod.checkRenamedThread(thread, sender, () -> {});
        verifyStrikesGiven(1);
    }
    
    @Test
    public void noticeOfAViolatingNewThreadIsDeletedWithoutAnotherStrike()
    {
        automod.checkNewThreadName(thread, sender, () -> {});
        Message notice = discord.creationNotice(thread, sender);
        automod.performAutomod(notice, false);
        verify(notice).delete();
        verifyStrikesGiven(1);
    }
    
    @Test
    public void threadCreationNoticesAreNotCountedAsFlooding()
    {
        discord.database.spamRules.setRule(discord.guild, SpamRule.FLOOD, new SpamRuleSetting(1, 1));
        when(thread.getName()).thenReturn("雑談");
        automod.performAutomod(discord.message(sender, "作りました"), false);
        Message notice = discord.creationNotice(thread, sender);
        automod.performAutomod(notice, false);
        verify(notice, never()).delete();
        assertDeletedAndStruck(discord.message(sender, "見てください"), 1);
    }
    
    @Test
    public void nameBeforeTheFirstViolationIsRestoredWhenRenamedTwiceInARow()
    {
        when(discord.vortex.getConfig()).thenReturn(ConfigFactory.parseString("prune-terms = []"));
        when(discord.vortex.getAutoMod()).thenReturn(automod);
        discord.grantBotPermissions();
        discord.recordRenameInAuditLog(thread, sender);
        Listener listener = new Listener(discord.vortex);
        listener.onEvent(discord.renamed(thread, "雑談"));
        listener.onEvent(discord.renamed(thread, "配布 scam.example"));
        ArgumentCaptor<String> restoredNames = ArgumentCaptor.forClass(String.class);
        verify(thread.getManager(), atLeastOnce()).setName(restoredNames.capture());
        assertEquals("雑談", restoredNames.getAllValues().getLast());
    }
    
    private void assertDeletedAndStruck(Message message, int strikesGivenSoFar)
    {
        automod.performAutomod(message, false);
        verify(message).delete();
        verifyStrikesGiven(strikesGivenSoFar);
    }
    
    private void verifyStrikesGiven(int times)
    {
        verify(discord.strikes, times(times)).applyStrikes(any(), any(), any(), anyInt(), any());
    }
}
