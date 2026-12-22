/*
 * Copyright 2016 John Grosh (jagrosh).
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

import com.jagrosh.vortex.database.managers.GuildSelectionManager.GuildSelection;
import com.jagrosh.vortex.database.managers.GuildToggleManager.GuildToggle;
import java.time.Duration;
import com.jagrosh.vortex.utils.LogUtil;
import com.jagrosh.vortex.database.managers.ProtectionManager.ProtectionSettings;
import com.jagrosh.vortex.Constants;
import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.database.managers.AutomodManager;
import com.jagrosh.vortex.automod.InviteResolver.ResolvedInvite;
import com.jagrosh.vortex.database.managers.AutomodManager.AutomodSettings;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.logging.MessageCache.CachedMessage;
import com.jagrosh.vortex.utils.FixedCache;
import com.jagrosh.vortex.utils.FormatUtil;
import com.jagrosh.vortex.utils.OtherUtil;
import com.jagrosh.vortex.utils.Usage;
import com.typesafe.config.Config;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.*;
import net.dv8tion.jda.api.entities.Guild.VerificationLevel;
import net.dv8tion.jda.api.entities.channel.attribute.IPostContainer;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildMessageChannel;
import net.dv8tion.jda.api.entities.channel.middleman.StandardGuildMessageChannel;
import net.dv8tion.jda.api.entities.messages.MessagePoll;
import net.dv8tion.jda.api.events.guild.member.GuildMemberJoinEvent;
import net.dv8tion.jda.api.exceptions.PermissionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 *
 * @author John Grosh (jagrosh)
 */
public class AutoMod
{
    // 招待コードとして拾う長さの上限。バニティURLは通常のコードより長い
    private static final int INVITE_CODE_MAX_LENGTH = 32;
    // 繰り返しをまとめる正規表現（後方参照）は長文で急に重くなるので、この長さを超える本文にはかけない
    private static final int CONDENSE_MAX_LENGTH = 500;
    // 重複投稿の警告のあと、何分前までの同じ人の投稿をまとめて消すか
    private static final int DUPLICATE_PURGE_MINUTES = 2;
    // 同じ内容でも、前の投稿からこの秒数を過ぎていれば重複と数えない
    private static final int DUPLICATE_WINDOW_SECONDS = 30;
    // 「連投をやめて」の警告を消すまでの時間
    private static final int CHANNEL_WARNING_MILLIS = 2500;
    // 新規メンバーの制限の警告を出しておく時間。初めて見る人が、いつから使えるかまで読めるように長くする
    private static final int NEW_MEMBER_WARNING_MILLIS = 10000;
    // 自動レイドモードを、最後の参加からこの秒数で解除する
    private static final int RAIDMODE_QUIET_SECONDS = 120;
    
    static final Pattern INVITES = Pattern.compile("discord\\s?(?:(?:\\.|dot|\\(\\.\\)|\\(dot\\))\\s?gg|(?:app)?\\s?\\.\\s?com\\s?\\/\\s?invite)\\s?\\/\\s?([A-Z0-9-]{2,"+INVITE_CODE_MAX_LENGTH+"})",
            Pattern.CASE_INSENSITIVE);
    
    // Amazonの共有ボタンが付ける「ref=cm_sw_…」は、共有した場所を表す値で、紹介コードではない
    static final Pattern REF = Pattern.compile("https?:\\/\\/\\S+(?:\\/ref\\/|[?&#]ref(?:errer|erral)?=(?!cm_sw_))\\S+", Pattern.CASE_INSENSITIVE);
    
    private static final String CONDENSER = "(.+?)\\s*(\\1\\s*)+";
    private static final Logger LOG = LoggerFactory.getLogger("AutoMod");
    public  static final String RESTORE_MUTE_ROLE_AUDIT = "Restoring Muted Role";
    // 添付ファイルとメッセージの連投を数える時間の幅
    private final static int RATE_WINDOW_SECONDS = 10;
    private final RateWindow newMemberWarnings = new RateWindow(NEW_MEMBER_WARNING_MILLIS);
    private final RateWindow recentAttachments = new RateWindow(RATE_WINDOW_SECONDS * 1000L);
    private final RateWindow recentMessages = new RateWindow(RATE_WINDOW_SECONDS * 1000L);
    
    private final Vortex vortex;
    
    private String[] refLinkList;
    // プロキシが設定されていなければnull
    private final RedirectInspector redirectInspector;
    private final InviteResolver inviteResolver = new InviteResolver();
    private final CopypastaResolver copypastaResolver = new CopypastaResolver();
    private final FixedCache<String,DupeStatus> spams = new FixedCache<>(3000);
    private final ThreadCreationStrikes threadCreationStrikes = new ThreadCreationStrikes();
    private final HashMap<Long,OffsetDateTime> latestGuildJoin = new HashMap<>();
    private final Usage usage = new Usage();
    
    public AutoMod(Vortex vortex, Config config)
    {
        this.vortex = vortex;
        String linkProxy = config.getString("link-proxy");
        this.redirectInspector = linkProxy.isEmpty() ? null : RedirectInspector.through(linkProxy);
        loadCopypastas();
        loadReferralDomains();
    }
    
    public final void loadCopypastas()
    {
        this.copypastaResolver.load();
    }
    
    public final void loadReferralDomains()
    {
        this.refLinkList = OtherUtil.readLines("referral_domains");
    }
    
    /**
     * @return リンクの転送先を調べるときに通るプロキシが設定されていればtrue
     */
    public boolean canResolveLinks()
    {
        return redirectInspector != null;
    }
    
    public Usage getUsage()
    {
        return usage;
    }
    
    public void enableRaidMode(Guild guild, Member moderator, OffsetDateTime now, String reason)
    {
        vortex.getDatabase().settings.enableRaidMode(guild);
        if(guild.getVerificationLevel().getKey()<VerificationLevel.HIGH.getKey())
        {
            try
            {
                guild.getManager().setVerificationLevel(VerificationLevel.HIGH).reason("Enabling Anti-Raid Mode").queue();
            } catch(PermissionException ignore) {}
        }
        vortex.getModLogger().postRaidmodeCase(moderator, now, true, reason);
    }
    
    public void disableRaidMode(Guild guild, Member moderator, OffsetDateTime now, String reason)
    {
        VerificationLevel last = vortex.getDatabase().settings.disableRaidMode(guild);
        if(guild.getVerificationLevel()!=last)
        {
            try
            {
                guild.getManager().setVerificationLevel(last).reason("Disabling Anti-Raid Mode").queue();
            } catch(PermissionException ignore) {}
        }
        vortex.getModLogger().postRaidmodeCase(moderator, now, false, reason);
    }
    
    /**
     * @return 参加時の検査（アカウントの古さ、アイコンの有無）で弾いて、キックしたならtrue
     */
    private boolean kickedByJoinGate(GuildMemberJoinEvent event)
    {
        Guild guild = event.getGuild();
        ProtectionSettings protection = vortex.getDatabase().protection.getSettings(guild);
        if(!protection.hasJoinGate() || !guild.getSelfMember().hasPermission(Permission.KICK_MEMBERS))
            return false;
        Duration accountAge = Duration.between(event.getUser().getTimeCreated(), OffsetDateTime.now());
        JoinGate.Rejection rejection = JoinGate.rejectionOf(accountAge, event.getUser().getAvatarId() != null, protection);
        if(rejection == null)
            return false;
        Localizer t = vortex.localizer(guild);
        String audit = LogUtil.auditReasonFormat(guild.getSelfMember(), t.text("joingate.reason." + rejection.key));
        OtherUtil.safeDM(event.getUser(), t.text("dm.joingate." + rejection.key, guild.getName(), protection.minAccountAgeHours()), true, 
                () -> guild.kick(event.getMember()).reason(audit).queue(success -> {}, failure -> {}));
        return true;
    }
    
    public void memberJoin(GuildMemberJoinEvent event)
    {
        // completely ignore bots for raidmode
        if(event.getMember().getUser().isBot())
            return;
        
        if(kickedByJoinGate(event))
            return;
        
        boolean inRaidMode = vortex.getDatabase().settings.getSettings(event.getGuild()).isInRaidMode();
        AutomodSettings ams = vortex.getDatabase().automod.getSettings(event.getGuild());
        OffsetDateTime now = OffsetDateTime.now();
        boolean kicking = false;
        
        // if we're in raid mode...
        if(inRaidMode)
        {
            // ...and this server uses auto raid mode, check if we should be turning it off automatically
            // this means that we should turn it off if the latest attempted join was more than 2 minutes ago
            if(ams.useAutoRaidMode() 
                    && latestGuildJoin.containsKey(event.getGuild().getIdLong()) 
                    && latestGuildJoin.get(event.getGuild().getIdLong()).until(now, ChronoUnit.SECONDS)>RAIDMODE_QUIET_SECONDS)
            {
                disableRaidMode(event.getGuild(), event.getGuild().getSelfMember(), now, vortex.localizer(event.getGuild()).text("raidmode.reason.quiet"));
            }
            // otherwise, boot 'em
            else if(event.getGuild().getSelfMember().hasPermission(Permission.KICK_MEMBERS))
            {
                kicking = true;
            }
        }
        
        // now, if we're not in raid mode, and auto mode is enabled
        else if(ams.useAutoRaidMode())
        {
            // find the time that we should be looking after, and count the number of people that joined after that
            OffsetDateTime min = event.getMember().getTimeJoined().minusSeconds(ams.raidmodeTime);
            long recent = event.getGuild().getMemberCache().stream().filter(m -> !m.getUser().isBot() && m.getTimeJoined().isAfter(min)).count();
            if(recent>=ams.raidmodeNumber)
            {
                enableRaidMode(event.getGuild(), event.getGuild().getSelfMember(), now, vortex.localizer(event.getGuild()).text("raidmode.reason.joinRate", ams.raidmodeNumber, ams.raidmodeTime));
                kicking = true;
            }
        }
        
        if(kicking)
        {
            OtherUtil.safeDM(event.getUser(), vortex.localizer(event.getGuild()).text("dm.raidKick", event.getGuild().getName()), true, () -> 
                    {
                        try
                        {
                            event.getGuild().kick(event.getMember()).reason("Anti-Raid Mode").queue();
                        }catch(Exception ignore){}
                    });
        }
        else
        {
            // ミュート中に退出して入り直した人には、ミュートロールを付け直す（タイムアウトはDiscord側で維持される）
            Role mutedRole = vortex.getDatabase().settings.getSettings(event.getGuild()).getMutedRole(event.getGuild());
            if(mutedRole!=null && vortex.getDatabase().tempmutes.isMuted(event.getMember()))
            {
                try
                {
                    event.getGuild().addRoleToMember(event.getMember(), mutedRole).reason(RESTORE_MUTE_ROLE_AUDIT).queue();
                } catch(Exception ignore){}
            }
            dehoist(event.getMember());
        }
        
        latestGuildJoin.put(event.getGuild().getIdLong(), now);
    }
    
    
    private boolean shouldPerformAutomod(Member member, GuildMessageChannel channel)
    {
        // ignore users not in the guild
        if(member==null)
            return false;
        
        // ignore broken guilds
        if(member.getGuild().getOwner()==null)
            return false;
        
        // ignore bots
        if(member.getUser().isBot())
            return false;
        
        // ignore users vortex cant interact with
        if(!member.getGuild().getSelfMember().canInteract(member))
            return false;

        // ignore users that can kick
        if(member.hasPermission(Permission.KICK_MEMBERS))
            return false;

        // ignore users that can ban
        if(member.hasPermission(Permission.BAN_MEMBERS))
            return false;

        // ignore users that can manage server
        if(member.hasPermission(Permission.MANAGE_SERVER))
            return false;

        // if a channel is specified, ignore users that can manage messages in that channel
        if(channel!=null && (member.hasPermission(channel, Permission.MESSAGE_MANAGE) || vortex.getDatabase().ignores.isIgnored(channel)))
            return false;
        
        if(vortex.getDatabase().ignores.isIgnored(member))
            return false;
        
        return true;
    }
    
    public void dehoist(Member member)
    {
        if(!member.getGuild().getSelfMember().hasPermission(Permission.NICKNAME_MANAGE))
            return;
        
        if(!shouldPerformAutomod(member, null))
            return;
        
        AutomodSettings settings = vortex.getDatabase().automod.getSettings(member.getGuild());
        if(settings==null || settings.dehoistChar==(char)0 || !OtherUtil.isHoisted(member, settings.dehoistChar))
            return;
        
        try
        {
            usage.increment(member.getGuild().getIdLong());
            OtherUtil.dehoist(member, settings.dehoistChar);
        }
        catch(Exception ignore) {}
    }
    
    /**
     * @param isEdit 既にあるメッセージの編集ならtrue。重複・@everyone・メンション数は投稿時にしか意味が無いので、編集では検査しない
     *               （同じ本文のままの編集が重複になる、編集で足したメンションは通知されない、のため）
     */
    public void performAutomod(Message message, boolean isEdit) 
    {
        GuildMessageChannel channel = message.getGuildChannel();
        
        // 削除できないのは、Discordが送るお知らせだけ。スレッド名の変更のお知らせは本文が新しい名前になっているが、名前は checkRenamedThread で検査する
        if(!message.getType().canDelete())
            return;
        
        // トークンは、貼った本人を守るために消す。モデレーターや管理者が貼った場合も同じなので、対象外の判定より前に見る
        if(deletedLeakedToken(message))
            return;
        
        //ignore users with Manage Messages, Kick Members, Ban Members, Manage Server, or anyone the bot can't interact with
        if(!shouldPerformAutomod(message.getMember(), channel))
            return;
        
        if(punishedForHoneypot(message))
            return;
        
        //get the settings
        AutomodSettings settings = vortex.getDatabase().automod.getSettings(message.getGuild());
        if(settings==null)
            return;

        // check the channel for channel-specific settings
        String topic = topicOf(channel);
        boolean preventSpam = topic==null || !topic.toLowerCase().contains("{spam}");
        boolean preventInvites = topic==null || !topic.toLowerCase().contains("{invites}");

        // get additional settings and data from the database
        List<Long> inviteWhitelist = !preventInvites ? Collections.emptyList()
                : vortex.getDatabase().inviteWhitelist.readWhitelist(message.getGuild());
        List<Filter> filters = vortex.getDatabase().filters.getFilters(message.getGuild());
        usage.increment(message.getGuild().getIdLong());
        
        // detect status of different automod features
        String shownText = shownText(message);
        String linkText = withDecodedCopy(shownText);
        // 投稿したときだけ意味がある検査をするか。Discordが送るお知らせ（スレッドの作成など）は、本人の投稿として数えない
        boolean isPost = !isEdit && !message.getType().isSystem();
        Localizer t = vortex.localizer(message.getGuild());
        AutomodStatus currentStatus = new AutomodStatus(t);
        if(preventSpam)
        {
            if(isPost)
                runAntiDuplicate(settings, currentStatus, message, shownText);
            runMaxLines(settings, currentStatus, message.getContentRaw());
            runAntiCopypasta(settings, currentStatus, shownText);
            if(isPost)
                runAntiEveryone(settings, currentStatus, message);
        }
        if(preventInvites)
        {
            runAntiInvite(settings, currentStatus, message.getGuild(), linkText, inviteWhitelist);
        }
        if(isPost)
        {
            runAntiMention(settings, currentStatus, message);
            runAntiMentionRoles(settings, currentStatus, message);
        }
        runAntiReferral(settings, currentStatus, linkText);
        runFilters(currentStatus, linkText, filters);
        if(preventSpam)
            runSpamRules(currentStatus, message, shownText, isPost);
        restrictNewMember(currentStatus, message, linkText);
        
        // delete the message if applicable
        if(currentStatus.deleteMessage)
        {
            try
            {
                message.delete().reason("Automod").queue(v->{}, f->{});
            }catch(PermissionException ignore){}
        }
        
        // send a short 'warning' message that self-deletes
        if(currentStatus.channelWarning != null && channel.canTalk()) 
        {
            channel.sendMessage(message.getAuthor().getAsMention() + Constants.WARNING + " " + currentStatus.channelWarning)
                    .queue(m -> m.delete().queueAfter(currentStatus.channelWarningMillis, TimeUnit.MILLISECONDS, s->{}, f->{}), f->{});
        }
        
        // assign strikes if necessary
        if(currentStatus.strikeTotal > 0)
            strikeSender(message, currentStatus.strikeTotal, currentStatus.reasons());
        
        // 本文の検査で消さなかったメッセージは、リンクの転送先も検査する
        if(!currentStatus.deleteMessage)
            inspectRedirects(new RedirectCheck(message.getMember(), linkText, settings, preventInvites, inviteWhitelist, filters), (chain, status) -> 
            {
                try
                {
                    message.delete().reason("Automod").queue(v->{}, f->{});
                }catch(PermissionException ignore){}
                if(status.strikeTotal > 0)
                    strikeSender(message, status.strikeTotal, t.text("automod.reason.redirect", status.reasons()));
                vortex.getCustomMessageDispatcher().sendLinkRedirect(message.getMember(), message.getGuildChannel(), chain);
            });
    }
    
    private void strikeSender(Message message, int strikes, String reasons)
    {
        // スレッドの作成のお知らせは、本文がスレッドの名前になっている。ストライクは checkNewThreadName で与える
        if(message.getType() == MessageType.THREAD_CREATED)
            return;
        if(message.getGuildChannel() instanceof ThreadChannel thread && !threadCreationStrikes.claimForMessage(thread, message.getMember()))
            return;
        vortex.getStrikeHandler().applyStrikes(message.getGuild().getSelfMember(), latestTime(message), message.getAuthor(), strikes, reasons);
    }
    
    /**
     * 転送先を検査する文と、適用する設定。
     *
     * @param sender 文を書いた人
     */
    private record RedirectCheck(Member sender, String text, AutomodSettings settings, boolean preventInvites, 
            List<Long> inviteWhitelist, List<Filter> filters)
    {
        private boolean isNeeded()
        {
            return settings.resolveUrls && ((preventInvites && settings.inviteStrikes > 0) || settings.refStrikes > 0 || !filters.isEmpty());
        }
    }
    
    /**
     * 文の中のリンクの転送先に、招待・リファラル・フィルターの検査を適用する。接続を待つので、別のスレッドで進める。
     *
     * @param onViolation 違反が見つかったときに1回だけ、別のスレッドで呼ばれる
     */
    private void inspectRedirects(RedirectCheck check, BiConsumer<RedirectChain, AutomodStatus> onViolation)
    {
        if(redirectInspector == null || !check.isNeeded())
            return;
        Guild guild = check.sender().getGuild();
        redirectInspector.inspect(check.sender(), LinkExtractor.linksIn(check.text()), chain -> 
        {
            AutomodStatus status = new AutomodStatus(vortex.localizer(guild));
            String redirectText = withDecodedCopy(chain.redirectText());
            if(check.preventInvites())
                runAntiInvite(check.settings(), status, guild, redirectText, check.inviteWhitelist());
            runAntiReferral(check.settings(), status, chain.redirectTextOnOtherSites());
            runFilters(status, redirectText, check.filters());
            if(!status.deleteMessage)
                return false;
            onViolation.accept(chain, status);
            return true;
        });
    }
    
    /**
     * 作成されたスレッドの名前（フォーラムの投稿のタイトル）を検査し、違反していれば作成者にストライクを与える。
     *
     * @param onViolation 違反していたときに呼ばれる。リンクの転送先の違反では、あとから別のスレッドで呼ばれる
     */
    public void checkNewThreadName(ThreadChannel thread, Member creator, Runnable onViolation)
    {
        checkThreadName(thread, creator, (strikes, reasons) -> 
        {
            if(threadCreationStrikes.claimForName(thread, creator))
                strikeForThreadName(creator, strikes, reasons);
            onViolation.run();
        });
    }
    
    /**
     * 変更されたスレッドの名前（フォーラムの投稿のタイトル）を検査し、違反していれば変更した人にストライクを与える。
     *
     * @param onViolation 違反していたときに呼ばれる。リンクの転送先の違反では、あとから別のスレッドで呼ばれる
     */
    public void checkRenamedThread(ThreadChannel thread, Member renamer, Runnable onViolation)
    {
        checkThreadName(thread, renamer, (strikes, reasons) -> 
        {
            strikeForThreadName(renamer, strikes, reasons);
            onViolation.run();
        });
    }
    
    /**
     * 招待・リファラル・コピペ・フィルターの検査を、メッセージと同じ設定でスレッド名に適用する。
     *
     * @param responsible 名前を付けた人（スレッドの作成者、または名前を変えた人）
     * @param onViolation 違反していたときに、ストライクの数と理由を渡して呼ばれる。リンクの転送先の違反では、あとから別のスレッドで呼ばれる
     */
    private void checkThreadName(ThreadChannel thread, Member responsible, BiConsumer<Integer, String> onViolation)
    {
        if(!shouldPerformAutomod(responsible, thread))
            return;
        Guild guild = thread.getGuild();
        AutomodSettings settings = vortex.getDatabase().automod.getSettings(guild);
        if(settings==null)
            return;
        String topic = topicOf(thread);
        boolean preventSpam = topic==null || !topic.toLowerCase().contains("{spam}");
        boolean preventInvites = topic==null || !topic.toLowerCase().contains("{invites}");
        List<Long> inviteWhitelist = vortex.getDatabase().inviteWhitelist.readWhitelist(guild);
        List<Filter> filters = vortex.getDatabase().filters.getFilters(guild);
        String name = withDecodedCopy(thread.getName());
        
        Localizer t = vortex.localizer(guild);
        AutomodStatus status = new AutomodStatus(t);
        if(preventSpam)
            runAntiCopypasta(settings, status, name);
        if(preventInvites)
            runAntiInvite(settings, status, guild, name, inviteWhitelist);
        runAntiReferral(settings, status, name);
        runFilters(status, name, filters);
        if(status.strikeTotal > 0)
        {
            onViolation.accept(status.strikeTotal, status.reasons());
            return;
        }
        inspectRedirects(new RedirectCheck(responsible, name, settings, preventInvites, inviteWhitelist, filters), (chain, redirectStatus) -> 
        {
            if(redirectStatus.strikeTotal <= 0)
                return;
            onViolation.accept(redirectStatus.strikeTotal, t.text("automod.reason.redirect", redirectStatus.reasons()));
            vortex.getCustomMessageDispatcher().sendLinkRedirect(responsible, thread.getParentChannel(), chain);
        });
    }
    
    private void strikeForThreadName(Member responsible, int strikes, String reasons)
    {
        Guild guild = responsible.getGuild();
        usage.increment(guild.getIdLong());
        vortex.getStrikeHandler().applyStrikes(guild.getSelfMember(), OffsetDateTime.now(), responsible.getUser(), 
                strikes, vortex.localizer(guild).text("automod.reason.threadTitle", reasons));
    }
    
    private void runAntiDuplicate(AutomodSettings settings, AutomodStatus currentStatus, Message message, String text)
    {
        if(!settings.useAntiDuplicate())
            return;
        // ボイスメッセージはどれも同じファイル名で本文が無く、内容を比べられない
        if(message.isVoiceMessage())
            return;
        String content = duplicateKey(message, text);
        if(content.isEmpty())
            return;
        String key = message.getAuthor().getId()+"|"+message.getGuild().getId();
        OffsetDateTime now = latestTime(message);
        int offenses;
        synchronized(spams)
        {
            DupeStatus status = spams.get(key);
            if(status==null)
            {
                spams.put(key, new DupeStatus(content, now));
                return;
            }
            offenses = status.update(content, now);
        }

        if(offenses==settings.dupeDeleteThresh)
        {
            currentStatus.channelWarning = currentStatus.t.text("automod.warning.spam");
            purgeMessages(message.getGuild(), m -> m.getAuthorId()==message.getAuthor().getIdLong() 
                    && m.getTimeCreated().plusMinutes(DUPLICATE_PURGE_MINUTES).isAfter(now));
        }
        else if(offenses>settings.dupeDeleteThresh)
            currentStatus.deleteMessage();

        if(offenses >= settings.dupeStrikeThresh)
        {
            currentStatus.addStrikes(settings.dupeStrikes);
            currentStatus.appendReason("automod.reason.duplicates");
        }
    }
    
    private void runAntiMention(AutomodSettings settings, AutomodStatus currentStatus, Message message)
    {
        if(settings.maxMentions < AutomodManager.MENTION_MINIMUM)
            return;
        long mentions = message.getMentions().getUsers().stream().filter(u -> !u.isBot() && !u.equals(message.getAuthor())).distinct().count();
        if(mentions > settings.maxMentions)
        {
            currentStatus.addStrikes((int)(mentions - settings.maxMentions));
            currentStatus.appendReason("automod.reason.userMentions", mentions);
            currentStatus.deleteMessage();
        }
    }
    
    private void runAntiMentionRoles(AutomodSettings settings, AutomodStatus currentStatus, Message message)
    {
        if(settings.maxRoleMentions < AutomodManager.ROLE_MENTION_MINIMUM)
            return;
        long mentions = message.getMentions().getRoles().stream().distinct().count();
        if(mentions > settings.maxRoleMentions)
        {
            currentStatus.addStrikes((int)(mentions - settings.maxRoleMentions));
            currentStatus.appendReason("automod.reason.roleMentions", mentions);
            currentStatus.deleteMessage();
        }
    }
    
    private void runMaxLines(AutomodSettings settings, AutomodStatus currentStatus, String text)
    {
        if(settings.maxLines>0)
        {
            int count = text.split("\n").length;
            if(count > settings.maxLines)
            {
                currentStatus.addStrikes((int) Math.ceil((double)(count-settings.maxLines)/settings.maxLines));
                currentStatus.appendReason("automod.reason.lines", count);
                currentStatus.deleteMessage();
            }
        }
    }
    
    private void runAntiCopypasta(AutomodSettings settings, AutomodStatus currentStatus, String text)
    {
        if(settings.copypastaStrikes <= 0)
            return;
        String copypastaName = copypastaResolver.getCopypasta(text);
        if(copypastaName!=null)
        {
            currentStatus.addStrikes(settings.copypastaStrikes);
            currentStatus.appendReason("automod.reason.copypasta", copypastaName);
            currentStatus.deleteMessage();
        }
    }
    
    private void runAntiEveryone(AutomodSettings settings, AutomodStatus currentStatus, Message message)
    {
        if(settings.everyoneStrikes <= 0 || message.getMember().hasPermission(message.getGuildChannel(), Permission.MESSAGE_MENTION_EVERYONE))
            return;
        // コードとして書いたものと、\ でエスケープしたものは通知されない
        String filtered = message.getContentRaw().replace("`@everyone`", "").replace("`@here`", "")
                .replace("\\@everyone", "").replace("\\@here", "");
        if(filtered.contains("@everyone") || filtered.contains("@here")
                || message.getMentions().getRoles().stream().anyMatch(role -> role.getName().equalsIgnoreCase("everyone") || role.getName().equalsIgnoreCase("here")))
        {
            currentStatus.addStrikes(settings.everyoneStrikes);
            currentStatus.appendReason("automod.reason.everyone");
            currentStatus.deleteMessage();
        }
    }
    
    private void runAntiInvite(AutomodSettings settings, AutomodStatus currentStatus, Guild guild, String text, List<Long> inviteWhitelist)
    {
        if(settings.inviteStrikes <= 0)
            return;
        Matcher m = INVITES.matcher(text);
        while(m.find())
        {
            String inviteCode = m.group(1);
            ResolvedInvite invite = inviteResolver.resolve(inviteCode, guild.getJDA());
            LOG.info("Resolving invite in " + guild.getId() + ": " + inviteCode + " -> " + invite);
            if(invite.isAdvertisementIn(guild.getIdLong(), inviteWhitelist))
            {
                currentStatus.addStrikes(settings.inviteStrikes);
                currentStatus.appendReason("automod.reason.invite");
                currentStatus.deleteMessage();
                return;
            }
        }
    }
    
    private void runAntiReferral(AutomodSettings settings, AutomodStatus currentStatus, String text)
    {
        if(settings.refStrikes <= 0)
            return;
        Matcher m = REF.matcher(text);
        boolean found = false;
        if(m.find())
            found = true;
        else
        {
            String lower = text.toLowerCase();
            for(String reflink: refLinkList)
                if(lower.contains(reflink))
                {
                    found = true;
                    break;
                }
        }
        if(found)
        {
            currentStatus.addStrikes(settings.refStrikes);
            currentStatus.appendReason("automod.reason.referral");
            currentStatus.deleteMessage();
        }
    }
    
    /**
     * @return トークンの削除が有効なサーバーの、Discordのトークンを含むメッセージならtrue（Botのメッセージは除く）
     */
    public boolean containsGuardedToken(Message message)
    {
        return !message.getAuthor().isBot() && vortex.getDatabase().toggles.isEnabled(message.getGuild(), GuildToggle.TOKEN_GUARD)
                && SpamDetectors.containsDiscordToken(message.getContentRaw());
    }
    
    /**
     * @return Discordのトークンを含むメッセージで、削除したならtrue。貼った人は被害者なので、ストライクは与えない
     */
    private boolean deletedLeakedToken(Message message)
    {
        if(!containsGuardedToken(message))
            return false;
        // メッセージログに本文（トークン）を書き写さないよう、消す前に覚えている本文を捨てる
        vortex.getMessageCache().pullMessage(message.getGuild(), message.getIdLong());
        message.delete().reason("Automod").queue(success -> {}, failure -> {});
        GuildMessageChannel channel = message.getGuildChannel();
        if(channel.canTalk())
            channel.sendMessage(message.getAuthor().getAsMention() + " " + Constants.WARNING + " " 
                    + vortex.localizer(message.getGuild()).text("automod.warning.token")).queue(success -> {}, failure -> {});
        return true;
    }
    
    /**
     * @return ハニーポットのチャンネル（その中のスレッドを含む）への投稿で、削除してストライクを与えたならtrue
     */
    private boolean punishedForHoneypot(Message message)
    {
        ProtectionSettings protection = vortex.getDatabase().protection.getSettings(message.getGuild());
        if(protection.honeypotStrikes() == 0)
            return false;
        GuildMessageChannel channel = message.getGuildChannel();
        long containerId = channel instanceof ThreadChannel thread ? thread.getParentChannel().getIdLong() : channel.getIdLong();
        if(!vortex.getDatabase().selections.getIds(message.getGuild(), GuildSelection.HONEYPOT_CHANNELS).contains(containerId))
            return false;
        message.delete().reason("Automod").queue(success -> {}, failure -> {});
        vortex.getStrikeHandler().applyStrikes(message.getGuild().getSelfMember(), latestTime(message), message.getAuthor(), 
                protection.honeypotStrikes(), vortex.localizer(message.getGuild()).text("automod.reason.honeypot"));
        return true;
    }
    
    /**
     * 参加から間もない人の、禁止されている内容のメッセージを削除する。知らずに送っただけの人が多いので、ストライクは付与しない。
     */
    private void restrictNewMember(AutomodStatus currentStatus, Message message, String text)
    {
        // 「参加しました」のお知らせも、参加した本人のメッセージとして届く
        if(message.getType().isSystem())
            return;
        long minutesSinceJoin = message.getMember().getTimeJoined().until(OffsetDateTime.now(), ChronoUnit.MINUTES);
        vortex.getDatabase().newMemberRestrictions.getMinutes(message.getGuild()).entrySet().stream()
                .filter(restriction -> minutesSinceJoin < restriction.getValue() && restriction.getKey().matches(message, text))
                .findFirst()
                .ifPresent(restriction -> 
                {
                    currentStatus.deleteMessage();
                    // 連投されても、警告は1回だけ出す
                    String sender = message.getGuild().getId() + ":" + message.getAuthor().getId();
                    if(newMemberWarnings.add(sender, System.currentTimeMillis(), 1) > 1)
                        return;
                    currentStatus.channelWarning = currentStatus.t.text("newMember.warning." + restriction.getKey().key, 
                            FormatUtil.secondsToTime(TimeUnit.MINUTES.toSeconds(restriction.getValue()), currentStatus.t));
                    currentStatus.channelWarningMillis = NEW_MEMBER_WARNING_MILLIS;
                });
    }
    
    private void runSpamRules(AutomodStatus currentStatus, Message message, String text, boolean isPost)
    {
        vortex.getDatabase().spamRules.getRules(message.getGuild()).forEach((rule, setting) -> 
        {
            Object[] reasonArgs = spamRuleViolation(rule, setting.limit(), message, text, isPost);
            if(reasonArgs == null)
                return;
            currentStatus.addStrikes(setting.strikes());
            currentStatus.appendReason("automod.reason." + rule.key, reasonArgs);
            currentStatus.deleteMessage();
        });
    }
    
    /**
     * @return 違反していれば、理由の文に差し込む値。違反していなければnull
     */
    private Object[] spamRuleViolation(SpamRule rule, int limit, Message message, String text, boolean isPost)
    {
        switch(rule)
        {
            case EMOJIS:
                int emojis = SpamDetectors.countEmojis(text);
                return emojis > limit ? new Object[]{emojis} : null;
            case CAPS:
                int uppercasePercent = SpamDetectors.uppercasePercent(text);
                return uppercasePercent >= limit ? new Object[]{uppercasePercent} : null;
            case ZALGO:
                return SpamDetectors.containsZalgo(text) ? new Object[0] : null;
            case LINKS:
                return SpamDetectors.containsLink(text) ? new Object[0] : null;
            case ATTACHMENTS:
                // 編集では添付は増えないので、投稿のときだけ数える
                return isPost && !message.getAttachments().isEmpty() 
                        ? rateViolation(recentAttachments, message, message.getAttachments().size(), limit) : null;
            case FLOOD:
                return isPost ? rateViolation(recentMessages, message, 1, limit) : null;
            default:
                return null;
        }
    }
    
    private static Object[] rateViolation(RateWindow window, Message message, int amount, int limit)
    {
        String sender = message.getGuild().getId() + ":" + message.getAuthor().getId();
        int recent = window.add(sender, message.getTimeCreated().toInstant().toEpochMilli(), amount);
        if(recent <= limit)
            return null;
        window.reset(sender);
        return new Object[]{recent, RATE_WINDOW_SECONDS};
    }
    
    private void runFilters(AutomodStatus currentStatus, String text, List<Filter> filters)
    {
        if(filters.isEmpty())
            return;
        Filter mostStrikesFilter = null;
        for(Filter filter: filters)
            if((mostStrikesFilter == null || filter.strikes > mostStrikesFilter.strikes) && filter.test(text))
                mostStrikesFilter = filter;
        if(mostStrikesFilter != null)
        {
            currentStatus.addStrikes(mostStrikesFilter.strikes);
            currentStatus.appendReason("automod.reason.filter", mostStrikesFilter.name);
            currentStatus.deleteMessage();
        }
    }
    
    private void purgeMessages(Guild guild, Predicate<CachedMessage> predicate)
    {
        vortex.getMessageCache().getMessages(guild, predicate).stream()
                .collect(Collectors.groupingBy(CachedMessage::getChannelId)).entrySet().forEach(entry -> 
        {
            try
            {
                GuildMessageChannel channel = guild.getChannelById(GuildMessageChannel.class, entry.getKey());
                if(channel != null)
                    channel.purgeMessagesById(entry.getValue().stream().map(CachedMessage::getId).collect(Collectors.toList()));
            }
            catch(PermissionException ignore) {}
            catch(Exception ex) { LOG.error("Error in purging messages: ", ex); }
        });
    }
    
    /**
     * チャンネルごとの設定（{spam}、{invites}）を書くトピック。スレッドとフォーラムの投稿は親チャンネルのトピックを使う。
     */
    private static String topicOf(GuildMessageChannel channel)
    {
        if(channel instanceof ThreadChannel thread)
        {
            if(thread.getParentChannel() instanceof StandardGuildMessageChannel parent)
                return parent.getTopic();
            return thread.getParentChannel() instanceof IPostContainer forum ? forum.getTopic() : null;
        }
        return channel instanceof StandardGuildMessageChannel standard ? standard.getTopic() : null;
    }
    
    /**
     * 読む人に見える文字列。本文のほかに、本文が空になる形（転送、投票）の中身を含める。
     */
    private static String shownText(Message message)
    {
        StringBuilder sb = new StringBuilder(message.getContentRaw());
        message.getMessageSnapshots().forEach(snapshot -> sb.append("\n").append(snapshot.getContentRaw()));
        MessagePoll poll = message.getPoll();
        if(poll != null)
        {
            sb.append("\n").append(poll.getQuestion().getText());
            poll.getAnswers().forEach(answer -> sb.append("\n").append(answer.getText()));
        }
        return sb.toString();
    }
    
    /**
     * リンクとキーワードの検査に使う文字列。URLエンコードで隠したリンク（%64%69… など）を見つけるために、デコードした写しを後ろに足す。
     * 行数や重複の判定には使わない（写しの分だけ行が増え、内容も変わるため）。
     */
    private static String withDecodedCopy(String text)
    {
        if(text.indexOf('%') == -1)
            return text;
        try
        {
            String decoded = URLDecoder.decode(text.replace("+", "%2B"), StandardCharsets.UTF_8);
            return decoded.equals(text) ? text : text + "\n" + decoded;
        }
        catch(IllegalArgumentException malformedEncoding)
        {
            return text;
        }
    }
    
    private final static List<String> ZEROWIDTH = Arrays.asList("\u00AD", "\u034F", "\u17B4", "\u17B5", "\u180B", "\u180C", "\u180D", 
        "\u180E", "\u200B", "\u200C", "\u200D", "\u200E", "\u202A", "\u202C", "\u202D", "\u2060", "\u2061", "\u2062", 
        "\u2063", "\u2064", "\u2065", "\u2066", "\u2067", "\u2068", "\u2069", "\u206A", "\u206B", "\u206C", "\u206D", 
        "\u206E", "\u206F", "\uFE00", "\uFE01", "\uFE02", "\uFE03", "\uFE04", "\uFE05", "\uFE06", "\uFE07", "\uFE08", 
        "\uFE09", "\uFE0A", "\uFE0B", "\uFE0C", "\uFE0D", "\uFE0E", "\uFE0F", "\uFEFF", "\uFFF0", "\uFFF1", "\uFFF2", 
        "\uFFF3", "\uFFF4", "\uFFF5", "\uFFF6", "\uFFF7", "\uFFF8");
    
    /**
     * 重複の判定で比べる文字列。本文（見えない文字と繰り返しを除く）に、添付ファイルとスタンプを足したもの。
     * 添付ファイルは名前だけだと、貼り付けた別々の画像（どれも image.png）が同じに見えるので、サイズも含める。
     */
    private static String duplicateKey(Message m, String text)
    {
        StringBuilder sb = new StringBuilder(condense(text));
        m.getAttachments().forEach(at -> sb.append("\n").append(at.getFileName()).append(":").append(at.getSize()));
        m.getStickers().forEach(sticker -> sb.append("\nsticker:").append(sticker.getId()));
        return sb.toString().trim();
    }
    
    private static String condense(String text)
    {
        StringBuilder visible = new StringBuilder();
        text.chars().filter(c -> !ZEROWIDTH.contains(Character.toString((char)c))).forEach(c -> visible.append((char)c));
        String trimmed = visible.toString().trim();
        return trimmed.length() > CONDENSE_MAX_LENGTH ? trimmed : trimmed.replaceAll(CONDENSER, "$1");
    }
    
    private static OffsetDateTime latestTime(Message m)
    {
        return m.isEdited() ? m.getTimeEdited(): m.getTimeCreated();
    }
    
    /**
     * 1つのメッセージ（またはスレッド名）への検査の結果。
     */
    private class AutomodStatus
    {
        private final Localizer t;
        private final List<String> reasons = new ArrayList<>();
        private int strikeTotal = 0;
        private boolean deleteMessage = false;
        private String channelWarning = null;
        private int channelWarningMillis = CHANNEL_WARNING_MILLIS;
        
        private AutomodStatus(Localizer t)
        {
            this.t = t;
        }
        
        private void deleteMessage()
        {
            this.deleteMessage = true;
        }
        
        /**
         * @param key 理由の文のキー（automod.reason.*）
         */
        private void appendReason(String key, Object... args)
        {
            reasons.add(t.text(key, args));
        }
        
        /**
         * @return ストライクの理由を、サーバーの言語で並べたもの
         */
        private String reasons()
        {
            return String.join(t.text("automod.reason.separator"), reasons);
        }
        
        private void addStrikes(int value)
        {
            this.strikeTotal += value;
        }
    }
    
    private class DupeStatus
    {
        private String content;
        private OffsetDateTime time;
        private int count;
        
        private DupeStatus(String content, OffsetDateTime time)
        {
            this.content = content;
            this.time = time;
            count = 0;
        }
        
        private int update(String nextcontent, OffsetDateTime nexttime)
        {
            if(nextcontent.equals(content) && this.time.plusSeconds(DUPLICATE_WINDOW_SECONDS).isAfter(nexttime))
            {
                count++;
                this.time = nexttime;
                return count;
            }
            else
            {
                this.content = nextcontent;
                this.time = nexttime;
                count = 0;
                return count;
            }
        }
    }
}
