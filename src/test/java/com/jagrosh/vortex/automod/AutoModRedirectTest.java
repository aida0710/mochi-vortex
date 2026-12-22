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

import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.custommessage.CustomMessageDispatcher;
import com.jagrosh.vortex.database.Database;
import com.jagrosh.vortex.i18n.Language;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.i18n.Messages;
import com.typesafe.config.ConfigFactory;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.regex.Matcher;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.MessageType;
import net.dv8tion.jda.api.entities.SelfMember;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.entities.channel.unions.GuildMessageChannelUnion;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * リンクの転送先の違反で、メッセージやスレッドが処理されること。データベースは本物を使い、Discordとインターネットだけを代役にする。
 */
public class AutoModRedirectTest
{
    private final static long GUILD_ID = 100000000000000001L;
    private final static long POST_ID = 200000000000000001L;
    // 検査は別のスレッドで進むので、終わるまで待つ時間の上限
    private final static int WAIT_MILLIS = 10_000;
    private final static String LINK = "http://short.example/a";
    
    private final StrikeHandler strikes = mock(StrikeHandler.class);
    private final CustomMessageDispatcher customMessages = mock(CustomMessageDispatcher.class);
    private WebStandIn web;
    private Database database;
    private Guild guild;
    private Member sender;
    private AutoMod automod;
    
    @Before
    public void setUp() throws Exception
    {
        web = new WebStandIn();
        database = new Database("mem:vortex-automod-redirect", "sa", "");
        guild = mock(Guild.class, RETURNS_DEEP_STUBS);
        when(guild.getIdLong()).thenReturn(GUILD_ID);
        when(guild.getId()).thenReturn(Long.toString(GUILD_ID));
        SelfMember bot = mock(SelfMember.class);
        when(bot.canInteract(any(Member.class))).thenReturn(true);
        when(guild.getSelfMember()).thenReturn(bot);
        sender = mock(Member.class, RETURNS_DEEP_STUBS);
        when(sender.getGuild()).thenReturn(guild);
        when(sender.getRoles()).thenReturn(List.of());
        when(sender.getTimeJoined()).thenReturn(OffsetDateTime.now().minusYears(1));
        
        Vortex vortex = mock(Vortex.class);
        when(vortex.getDatabase()).thenReturn(database);
        when(vortex.getStrikeHandler()).thenReturn(strikes);
        when(vortex.getCustomMessageDispatcher()).thenReturn(customMessages);
        when(vortex.localizer(any())).thenReturn(new Localizer(new Messages(), Language.ofCode("ja")));
        automod = new AutoMod(vortex, ConfigFactory.parseString("link-proxy = \"127.0.0.1:" + web.address().getPort() + "\""));
        database.automod.setResolveUrls(guild, true);
    }
    
    @After
    public void tearDown()
    {
        web.close();
        database.shutdown();
    }
    
    @Test
    public void messageIsDeletedWhenItsLinkLeadsToFilteredContent()
    {
        database.filters.addFilter(guild, Filter.parseFilter("詐欺", 2, "*scam.example*"));
        web.redirect(LINK, "http://scam.example/login");
        Message message = message("[ここ](" + LINK + ")を見て");
        automod.performAutomod(message, false);
        verify(message, timeout(WAIT_MILLIS)).delete();
        verify(strikes, timeout(WAIT_MILLIS)).applyStrikes(any(), any(), any(), eq(2), eq("フィルター「詐欺」（リンクの転送先）"));
        verify(customMessages, timeout(WAIT_MILLIS)).sendLinkRedirect(any(), any(), eq(new RedirectChain(LINK, List.of("http://scam.example/login"))));
    }
    
    @Test
    public void messageIsDeletedWhenItsLinkLeadsToAReferralLink()
    {
        database.automod.setRefStrikes(guild, 3);
        web.redirect(LINK, "http://shop.example/?ref=friend");
        automod.performAutomod(message(LINK), false);
        verify(strikes, timeout(WAIT_MILLIS)).applyStrikes(any(), any(), any(), eq(3), eq("リファラルリンク（リンクの転送先）"));
    }
    
    @Test
    public void harmlessRedirectsArePassed()
    {
        database.automod.setRefStrikes(guild, 3);
        database.filters.addFilter(guild, Filter.parseFilter("詐欺", 2, "*scam.example*"));
        web.redirect("http://site.example/mypage", "http://login.site.example/?referrer=/mypage")
                .redirect(LINK, "http://www.amazon.example/dp/1?ref=cm_sw_r_cp_ud&social_share=cm_sw_r_cp_ud")
                .redirect("http://short.example/last", "http://scam.example/");
        // 最後のリンクだけが違反になるので、これが処理された時点で、前の2つは検査を通っている
        automod.performAutomod(message("http://site.example/mypage " + LINK + " http://short.example/last"), false);
        verify(customMessages, timeout(WAIT_MILLIS)).sendLinkRedirect(any(), any(), 
                eq(new RedirectChain("http://short.example/last", List.of("http://scam.example/"))));
        verify(strikes, times(1)).applyStrikes(any(), any(), any(), anyInt(), any());
    }
    
    @Test
    public void linksAreNotRequestedUnlessTheServerEnablesIt()
    {
        database.automod.setResolveUrls(guild, false);
        database.filters.addFilter(guild, Filter.parseFilter("詐欺", 2, "*scam.example*"));
        automod.performAutomod(message(LINK), false);
        database.automod.setResolveUrls(guild, true);
        automod.performAutomod(message("http://short.example/enabled"), false);
        verify(strikes, after(500).never()).applyStrikes(any(), any(), any(), anyInt(), any());
        assertEquals(List.of("http://short.example/enabled"), web.requested());
    }
    
    @Test
    public void threadIsPunishedWhenTheLinkInItsTitleLeadsToFilteredContent()
    {
        database.filters.addFilter(guild, Filter.parseFilter("詐欺", 2, "*scam.example*"));
        web.redirect(LINK, "http://scam.example/login");
        ThreadChannel thread = mock(ThreadChannel.class, RETURNS_DEEP_STUBS);
        when(thread.getGuild()).thenReturn(guild);
        when(thread.getName()).thenReturn("無料配布 " + LINK);
        Runnable onPunished = mock(Runnable.class);
        automod.checkThreadName(thread, sender, onPunished);
        verify(onPunished, timeout(WAIT_MILLIS)).run();
        verify(strikes).applyStrikes(any(), any(), any(), eq(2), eq("フィルター「詐欺」（リンクの転送先）（スレッドのタイトル）"));
    }
    
    @Test
    public void forumPostIsStruckOnceWhenBothItsTitleAndItsMessageViolate()
    {
        database.filters.addFilter(guild, Filter.parseFilter("詐欺", 2, "*scam.example*"));
        String titleLink = "http://short.example/title";
        CountDownLatch titleReleased = new CountDownLatch(1);
        web.redirect(LINK, "http://scam.example/login").redirect(titleLink, "http://scam.example/login").holdBack(titleLink, titleReleased);
        ThreadChannel post = mock(ThreadChannel.class, RETURNS_DEEP_STUBS);
        when(post.getGuild()).thenReturn(guild);
        when(post.getName()).thenReturn("無料配布 " + titleLink);
        when(post.getIdLong()).thenReturn(POST_ID);
        Message firstMessage = message(LINK);
        when(firstMessage.getGuildChannel().getIdLong()).thenReturn(POST_ID);
        Runnable onPunished = mock(Runnable.class);
        
        automod.checkThreadName(post, sender, onPunished);
        automod.performAutomod(firstMessage, false);
        verify(strikes, timeout(WAIT_MILLIS)).applyStrikes(any(), any(), any(), eq(2), eq("フィルター「詐欺」（リンクの転送先）"));
        titleReleased.countDown();
        verify(onPunished, timeout(WAIT_MILLIS)).run();
        verify(strikes, times(1)).applyStrikes(any(), any(), any(), anyInt(), any());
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
        GuildMessageChannelUnion channel = mock(GuildMessageChannelUnion.class);
        when(channel.getGuild()).thenReturn(guild);
        Message message = mock(Message.class, RETURNS_DEEP_STUBS);
        when(message.getGuild()).thenReturn(guild);
        when(message.getGuildChannel()).thenReturn(channel);
        when(message.getMember()).thenReturn(sender);
        when(message.getContentRaw()).thenReturn(content);
        when(message.getType()).thenReturn(MessageType.DEFAULT);
        when(message.getTimeCreated()).thenReturn(OffsetDateTime.now());
        when(message.getMessageSnapshots()).thenReturn(List.of());
        when(message.getPoll()).thenReturn(null);
        return message;
    }
}
