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

import com.typesafe.config.ConfigFactory;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.regex.Matcher;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * リンクの転送先の違反で、メッセージやスレッドが処理されること。Discordとインターネットは代役にする。
 */
public class AutoModRedirectTest
{
    private final static long POST_ID = 200000000000000001L;
    // 検査は別のスレッドで進むので、終わるまで待つ時間の上限
    private final static int WAIT_MILLIS = 10_000;
    private final static String LINK = "http://short.example/a";
    private final static String TITLE_LINK = "http://short.example/title";
    
    private WebStandIn web;
    private GuildStandIn discord;
    private Member sender;
    private AutoMod automod;
    
    @Before
    public void setUp() throws Exception
    {
        web = new WebStandIn();
        discord = new GuildStandIn("vortex-automod-redirect");
        sender = discord.member(300000000000000001L);
        automod = new AutoMod(discord.vortex, ConfigFactory.parseString("link-proxy = \"127.0.0.1:" + web.address().getPort() + "\""));
        discord.database.automod.setResolveUrls(discord.guild, true);
    }
    
    @After
    public void tearDown()
    {
        web.close();
        discord.close();
    }
    
    @Test
    public void messageIsDeletedWhenItsLinkLeadsToFilteredContent()
    {
        discord.database.filters.addFilter(discord.guild, Filter.parseFilter("詐欺", 2, "*scam.example*"));
        web.redirect(LINK, "http://scam.example/login");
        Message message = message("[ここ](" + LINK + ")を見て");
        automod.performAutomod(message, false);
        verify(message, timeout(WAIT_MILLIS)).delete();
        verify(discord.strikes, timeout(WAIT_MILLIS)).applyStrikes(any(), any(), any(), eq(2), eq("フィルター「詐欺」（リンクの転送先）"));
        verify(discord.customMessages, timeout(WAIT_MILLIS)).sendLinkRedirect(any(), any(), eq(new RedirectChain(LINK, List.of("http://scam.example/login"))));
    }
    
    @Test
    public void messageIsDeletedWhenItsLinkLeadsToAReferralLink()
    {
        discord.database.automod.setRefStrikes(discord.guild, 3);
        web.redirect(LINK, "http://shop.example/?ref=friend");
        automod.performAutomod(message(LINK), false);
        verify(discord.strikes, timeout(WAIT_MILLIS)).applyStrikes(any(), any(), any(), eq(3), eq("リファラルリンク（リンクの転送先）"));
    }
    
    @Test
    public void harmlessRedirectsArePassed()
    {
        discord.database.automod.setRefStrikes(discord.guild, 3);
        discord.database.filters.addFilter(discord.guild, Filter.parseFilter("詐欺", 2, "*scam.example*"));
        web.redirect("http://site.example/mypage", "http://login.site.example/?referrer=/mypage")
                .redirect(LINK, "http://www.amazon.example/dp/1?ref=cm_sw_r_cp_ud&social_share=cm_sw_r_cp_ud")
                .redirect("http://short.example/last", "http://scam.example/");
        // 最後のリンクだけが違反になるので、これが処理された時点で、前の2つは検査を通っている
        automod.performAutomod(message("http://site.example/mypage " + LINK + " http://short.example/last"), false);
        verify(discord.customMessages, timeout(WAIT_MILLIS)).sendLinkRedirect(any(), any(), 
                eq(new RedirectChain("http://short.example/last", List.of("http://scam.example/"))));
        verify(discord.strikes, times(1)).applyStrikes(any(), any(), any(), anyInt(), any());
    }
    
    @Test
    public void linksAreNotRequestedUnlessTheServerEnablesIt()
    {
        discord.database.automod.setResolveUrls(discord.guild, false);
        discord.database.filters.addFilter(discord.guild, Filter.parseFilter("詐欺", 2, "*scam.example*"));
        automod.performAutomod(message(LINK), false);
        discord.database.automod.setResolveUrls(discord.guild, true);
        automod.performAutomod(message("http://short.example/enabled"), false);
        verify(discord.strikes, after(500).never()).applyStrikes(any(), any(), any(), anyInt(), any());
        assertEquals(List.of("http://short.example/enabled"), web.requested());
    }
    
    @Test
    public void threadIsPunishedWhenTheLinkInItsTitleLeadsToFilteredContent()
    {
        discord.database.filters.addFilter(discord.guild, Filter.parseFilter("詐欺", 2, "*scam.example*"));
        web.redirect(LINK, "http://scam.example/login");
        Runnable onViolation = mock(Runnable.class);
        automod.checkNewThreadName(discord.thread(POST_ID, "無料配布 " + LINK), sender, onViolation);
        verify(onViolation, timeout(WAIT_MILLIS)).run();
        verify(discord.strikes).applyStrikes(any(), any(), any(), eq(2), eq("フィルター「詐欺」（リンクの転送先）（スレッドのタイトル）"));
    }
    
    @Test
    public void forumPostIsStruckOnceWhenTheLinksInItsTitleAndItsMessageBothViolate()
    {
        web.redirect(LINK, "http://scam.example/login");
        assertTitleIsNotStruckAfterFirstMessage(LINK, "フィルター「詐欺」（リンクの転送先）");
    }
    
    @Test
    public void forumPostIsStruckOnceWhenItsMessageViolatesBeforeTheLinkInItsTitleIsResolved()
    {
        assertTitleIsNotStruckAfterFirstMessage("http://scam.example/login", "フィルター「詐欺」");
    }
    
    private void assertTitleIsNotStruckAfterFirstMessage(String firstMessage, String messageStrikeReason)
    {
        discord.database.filters.addFilter(discord.guild, Filter.parseFilter("詐欺", 2, "*scam.example*"));
        CountDownLatch titleReleased = new CountDownLatch(1);
        web.redirect(TITLE_LINK, "http://scam.example/login").holdBack(TITLE_LINK, titleReleased);
        ThreadChannel post = discord.thread(POST_ID, "無料配布 " + TITLE_LINK);
        Runnable onViolation = mock(Runnable.class);
        
        automod.checkNewThreadName(post, sender, onViolation);
        automod.performAutomod(discord.messageIn(post, sender, firstMessage), false);
        verify(discord.strikes, timeout(WAIT_MILLIS)).applyStrikes(any(), any(), any(), eq(2), eq(messageStrikeReason));
        titleReleased.countDown();
        verify(onViolation, timeout(WAIT_MILLIS)).run();
        verify(discord.strikes, times(1)).applyStrikes(any(), any(), any(), anyInt(), any());
    }
    
    @Test
    public void renameIsStruckSeparatelyFromMessagesSentWhileItsLinkIsResolved()
    {
        discord.database.filters.addFilter(discord.guild, Filter.parseFilter("詐欺", 2, "*scam.example*"));
        CountDownLatch titleReleased = new CountDownLatch(1);
        web.redirect(LINK, "http://scam.example/login").redirect(TITLE_LINK, "http://scam.example/login").holdBack(TITLE_LINK, titleReleased);
        ThreadChannel post = discord.thread(POST_ID, "無料配布 " + TITLE_LINK);
        Runnable onViolation = mock(Runnable.class);
        
        automod.checkRenamedThread(post, sender, onViolation);
        automod.performAutomod(discord.messageIn(post, sender, LINK), false);
        verify(discord.strikes, timeout(WAIT_MILLIS)).applyStrikes(any(), any(), any(), eq(2), eq("フィルター「詐欺」（リンクの転送先）"));
        titleReleased.countDown();
        verify(onViolation, timeout(WAIT_MILLIS)).run();
        verify(discord.strikes).applyStrikes(any(), any(), any(), eq(2), eq("フィルター「詐欺」（リンクの転送先）（スレッドのタイトル）"));
    }
    
    @Test
    public void inviteCodeIsReadFromEveryFormOfInviteLink()
    {
        for(String invite: List.of("https://discord.gg/abc", "https://www.discord.gg/abc", "https://discord.com/invite/abc?utm=1", "https://discordapp.com/invite/abc/"))
        {
            Matcher matcher = AutoMod.INVITES.matcher(invite);
            assertTrue(invite, matcher.find());
            assertEquals(invite, "abc", matcher.group(1));
        }
    }
    
    private Message message(String content)
    {
        return discord.message(sender, content);
    }
}
