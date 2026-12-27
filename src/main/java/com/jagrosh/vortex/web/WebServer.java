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
package com.jagrosh.vortex.web;

import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.config.AutomodConfig;
import com.jagrosh.vortex.config.GuildConfigService.FilterDefinition;
import com.jagrosh.vortex.config.InvalidSettingException;
import com.jagrosh.vortex.i18n.Language;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.web.ChannelExportApi.ExportRequest;
import com.jagrosh.vortex.web.CustomMessageApi.CustomMessagesConfig;
import com.jagrosh.vortex.web.ForumSupportApi.ForumSupportConfig;
import com.jagrosh.vortex.web.GuildConfigApi.GeneralConfig;
import com.jagrosh.vortex.web.GuildConfigApi.IgnoreConfig;
import com.jagrosh.vortex.web.GuildConfigApi.PunishmentConfig;
import com.jagrosh.vortex.web.GuildConfigApi.SpamRuleConfig;
import com.jagrosh.vortex.web.LevelApi.LevelsConfig;
import com.jagrosh.vortex.web.SessionStore.User;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.Cookie;
import io.javalin.http.ForbiddenResponse;
import io.javalin.http.NotFoundResponse;
import io.javalin.http.SameSite;
import io.javalin.http.UnauthorizedResponse;
import io.javalin.http.staticfiles.Location;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Webの設定画面のHTTPサーバー。Discordログインと、設定を読み書きするAPIと、画面のファイルの配信を行う。
 * 入力の検証と保存は GuildConfigService と GuildConfigApi に任せ、ここは経路と認可だけを持つ。
 */
public class WebServer
{
    private final static Logger LOG = LoggerFactory.getLogger(WebServer.class);
    private final static String SESSION_COOKIE = "vortex_session";
    private final static String STATE_COOKIE = "vortex_oauth_state";
    // ログインを始めてからDiscordから戻るまでに許す秒数
    private final static int STATE_LIFETIME_SECONDS = 600;
    // 設定を変えるリクエストに必須のヘッダー。ほかのサイトのページからは、このヘッダーを付けたリクエストを送れない（CSRF対策）
    private final static String CSRF_HEADER = "X-Vortex-Request";
    // 設定画面が、表示に使っている言語（ja、en）を知らせるヘッダー
    private final static String LANGUAGE_HEADER = "X-Vortex-Language";
    private final static String USER_ATTRIBUTE = "user";
    
    private final Vortex vortex;
    private final WebConfig config;
    private final SessionStore sessions;
    private final DiscordOAuth oauth;
    private final GuildConfigApi api;
    private final ChannelExportApi channelExports;
    private final VerificationRoutes verification;
    
    public WebServer(Vortex vortex, WebConfig config)
    {
        this(vortex, config, new SessionStore());
    }
    
    /** テストで、Discordを通さずにログイン済みの状態を作るために、セッションを外から渡せるようにしている */
    WebServer(Vortex vortex, WebConfig config, SessionStore sessions)
    {
        this.vortex = vortex;
        this.config = config;
        this.sessions = sessions;
        this.oauth = new DiscordOAuth(config);
        this.api = new GuildConfigApi(vortex);
        this.channelExports = new ChannelExportApi(vortex.getChannelExportService());
        this.verification = new VerificationRoutes(vortex, config, oauth, sessions::randomToken);
    }
    
    /**
     * @return 起動したHTTPサーバー。止めるときと、待ち受けているポートを調べるときに使う
     */
    public Javalin start()
    {
        Javalin server = Javalin.create(javalin -> 
        {
            javalin.startup.showJavalinBanner = false;
            File staticDirectory = new File(config.staticDirectory());
            if(staticDirectory.isDirectory())
            {
                javalin.staticFiles.add(staticDirectory.getPath(), Location.EXTERNAL);
                // 画面はブラウザ側で経路を切り替えるので、ファイルの無いパスには index.html を返す
                javalin.spaRoot.addFile("/", new File(staticDirectory, "index.html").getPath(), Location.EXTERNAL);
            }
            else
                LOG.warn("The web page files were not found in '" + staticDirectory + "'; only the API will be served");
            
            javalin.routes.get("/invite", context -> context.redirect(BotInvite.url(config.clientId())));
            javalin.routes.get("/auth/login", this::login);
            javalin.routes.get("/auth/callback", this::callback);
            javalin.routes.get("/auth/verify", context -> verification.start(context, STATE_COOKIE, STATE_LIFETIME_SECONDS));
            javalin.routes.get("/verify-info/{guildId}", verification::info);
            javalin.routes.post("/auth/logout", this::logout);
            
            javalin.routes.before("/api/*", this::authenticate);
            javalin.routes.get("/api/session", context -> context.json(Map.of("user", context.<User>attribute(USER_ATTRIBUTE))));
            javalin.routes.get("/api/guilds", context -> context.json(api.manageableGuilds(user(context).id())));
            javalin.routes.get("/api/guilds/{guildId}/config", context -> 
            {
                Guild guild = guild(context);
                context.json(api.read(guild, guild.getMemberById(user(context).id())));
            });
            javalin.routes.put("/api/guilds/{guildId}/general", context -> 
                    save(context, guild -> api.writeGeneral(guild, context.bodyAsClass(GeneralConfig.class))));
            javalin.routes.post("/api/guilds/{guildId}/recommended", context -> save(context, guild -> api.config().applyRecommended(guild)));
            javalin.routes.put("/api/guilds/{guildId}/automod", context -> 
                    save(context, guild -> api.config().setAutomod(guild, context.bodyAsClass(AutomodConfig.class))));
            javalin.routes.put("/api/guilds/{guildId}/spam-rules", context -> 
                    save(context, guild -> api.writeSpamRules(guild, Arrays.asList(context.bodyAsClass(SpamRuleConfig[].class)))));
            javalin.routes.put("/api/guilds/{guildId}/custom-messages", context -> 
                    save(context, guild -> api.customMessages().write(guild, guild.getMemberById(user(context).id()), 
                            context.bodyAsClass(CustomMessagesConfig.class))));
            javalin.routes.put("/api/guilds/{guildId}/forum-supports", context -> 
                    save(context, guild -> api.forumSupports().write(guild, guild.getMemberById(user(context).id()), 
                            Arrays.asList(context.bodyAsClass(ForumSupportConfig[].class)))));
            javalin.routes.put("/api/guilds/{guildId}/levels", context -> 
                    save(context, guild -> api.levels().write(guild, guild.getMemberById(user(context).id()), 
                            context.bodyAsClass(LevelsConfig.class))));
            javalin.routes.put("/api/guilds/{guildId}/new-member-restrictions", context -> 
                    save(context, guild -> api.writeNewMemberRestrictions(guild, context.bodyAsClass(MinutesByRestriction.class))));
            javalin.routes.put("/api/guilds/{guildId}/punishments", context -> 
                    save(context, guild -> api.writePunishments(guild, Arrays.asList(context.bodyAsClass(PunishmentConfig[].class)))));
            javalin.routes.put("/api/guilds/{guildId}/filters", context -> 
                    save(context, guild -> api.config().replaceFilters(guild, Arrays.asList(context.bodyAsClass(FilterDefinition[].class)))));
            javalin.routes.put("/api/guilds/{guildId}/ignores", context -> 
                    save(context, guild -> api.writeIgnores(guild, context.bodyAsClass(IgnoreConfig.class))));
            javalin.routes.put("/api/guilds/{guildId}/invite-whitelist", context -> 
                    save(context, guild -> api.writeInviteWhitelist(guild, Arrays.asList(context.bodyAsClass(String[].class)))));
            
            javalin.routes.get("/api/guilds/{guildId}/channel-exports", context -> context.json(channelExports.read(member(context))));
            javalin.routes.post("/api/guilds/{guildId}/channel-exports", this::requestChannelExport);
            javalin.routes.delete("/api/guilds/{guildId}/channel-exports/{exportId}", this::deleteChannelExport);
            javalin.routes.get("/api/guilds/{guildId}/channel-exports/{exportId}/download", this::downloadChannelExport);
            
            javalin.routes.exception(InvalidSettingException.class, (invalid, context) -> 
                    context.status(422).json(Map.of("error", invalid.describe(pageLanguage(context)))));
        }).start(config.port());
        LOG.info("Web settings page is served on port " + config.port() + " (public URL: " + config.publicUrl() + ")");
        return server;
    }
    
    /**
     * @return 設定画面が表示に使っている言語（画面が X-Vortex-Language ヘッダーで知らせる）で文を取り出す口。
     *         ヘッダーが無い・知らない言語なら、Botの既定の言語
     */
    private Localizer pageLanguage(Context context)
    {
        Language language = Language.ofCode(context.header(LANGUAGE_HEADER));
        return new Localizer(vortex.getMessageCatalog(), language == null ? vortex.getDefaultLanguage() : language);
    }
    
    /** 新規メンバーの制限のリクエストの本文。JSONの読み取りに型を渡すために名前を付けている */
    private static class MinutesByRestriction extends LinkedHashMap<String,Integer> {}
    
    // ---- ログイン
    
    private void login(Context context)
    {
        String state = sessions.randomToken();
        context.cookie(cookie(STATE_COOKIE, state, STATE_LIFETIME_SECONDS));
        context.redirect(oauth.authorizeUrl(state));
    }
    
    private void callback(Context context)
    {
        String expectedState = context.cookie(STATE_COOKIE);
        context.removeCookie(STATE_COOKIE);
        String code = context.queryParam("code");
        // 利用者が認可を断ったとき（code が無い）と、ログインを始めたブラウザでないとき（state が合わない）は、ログインせずに戻す
        boolean stateMatches = expectedState != null && expectedState.equals(context.queryParam("state"));
        if(code == null && stateMatches && expectedState.startsWith(VerificationRoutes.STATE_PREFIX))
        {
            verification.declined(context, expectedState);
            return;
        }
        if(code == null || !stateMatches)
        {
            context.redirect("/?login=failed");
            return;
        }
        if(expectedState.startsWith(VerificationRoutes.STATE_PREFIX))
        {
            verification.finish(context, code, expectedState);
            return;
        }
        try
        {
            User user = oauth.fetchUser(code);
            context.cookie(cookie(SESSION_COOKIE, sessions.create(user), (int)SessionStore.SESSION_LIFETIME.toSeconds()));
            context.redirect("/");
        }
        catch(Exception failure)
        {
            if(failure instanceof InterruptedException)
                Thread.currentThread().interrupt();
            LOG.warn("Discord login failed: " + failure);
            context.redirect("/?login=failed");
        }
    }
    
    private void logout(Context context)
    {
        requireCsrfHeader(context);
        sessions.remove(context.cookie(SESSION_COOKIE));
        context.removeCookie(SESSION_COOKIE);
        context.status(204);
    }
    
    private Cookie cookie(String name, String value, int maxAgeSeconds)
    {
        return cookie(config, name, value, maxAgeSeconds);
    }
    
    /**
     * @return JavaScriptから読めず、ほかのサイトからのリクエストには付かないCookie
     */
    static Cookie cookie(WebConfig config, String name, String value, int maxAgeSeconds)
    {
        return new Cookie(name, value, "/", maxAgeSeconds, config.isHttps(), true, null, SameSite.LAX);
    }
    
    // ---- 認可
    
    /**
     * /api/ の全リクエストの前に通る。ログインしていなければ断り、設定を変えるリクエストにはCSRF対策のヘッダーを求める。
     */
    private void authenticate(Context context)
    {
        User user = sessions.find(context.cookie(SESSION_COOKIE));
        if(user == null)
            throw new UnauthorizedResponse("Please log in.");
        if(!context.method().name().equals("GET"))
            requireCsrfHeader(context);
        context.attribute(USER_ATTRIBUTE, user);
    }
    
    private static void requireCsrfHeader(Context context)
    {
        if(context.header(CSRF_HEADER) == null)
            throw new ForbiddenResponse("Missing the " + CSRF_HEADER + " header.");
    }
    
    private static User user(Context context)
    {
        return context.attribute(USER_ATTRIBUTE);
    }
    
    /**
     * @return パスのサーバー。Botが入っていない、または利用者に「サーバー管理」の権限が無ければ404
     *         （権限の無い人に、Botがそのサーバーに居るかどうかを教えないため、403と分けない）
     */
    private Guild guild(Context context)
    {
        Guild guild = api.manageableGuild(context.pathParam("guildId"), user(context).id());
        if(guild == null)
            throw new NotFoundResponse("Server not found.");
        return guild;
    }
    
    /**
     * @return パスのサーバーでの、ログイン中の利用者。「サーバー管理」の権限を持つことは、guild で確かめてある
     */
    private Member member(Context context)
    {
        return guild(context).getMemberById(user(context).id());
    }
    
    // ---- チャンネルのエクスポート
    
    private void requestChannelExport(Context context)
    {
        Member requester = member(context);
        ExportRequest request = context.bodyAsClass(ExportRequest.class);
        channelExports.request(requester, request);
        LOG.info("A channel export of " + request.channelId() + " in " + requester.getGuild().getId() + " was requested on the web by " + requester.getId());
        context.json(channelExports.read(requester));
    }
    
    private void deleteChannelExport(Context context)
    {
        Member member = member(context);
        if(!channelExports.delete(member, context.pathParam("exportId")))
            throw new NotFoundResponse("Export not found.");
        context.json(channelExports.read(member));
    }
    
    private void downloadChannelExport(Context context) throws IOException
    {
        ChannelExportApi.Download download = channelExports.download(member(context), context.pathParam("exportId"));
        if(download == null)
            throw new NotFoundResponse("Export not found.");
        // ブラウザに表示させず、必ずファイルとして保存させる（中身は投稿者が書いた文字列を含むHTMLで、このサイトのページとして開かせない）
        context.header("Content-Disposition", download.contentDisposition());
        context.header("Cache-Control", "private, no-store");
        // 手前のリバースプロキシ（nginx）に、大きい応答を一時ファイルへ溜めさせない
        context.header("X-Accel-Buffering", "no");
        // 大きさを知らせて、ブラウザが残りの時間を表示できるようにする
        context.header("Content-Length", Long.toString(Files.size(download.file())));
        context.contentType("application/zip");
        // 途中からの取得（Range）には対応せず、常に全体を返す。ファイルは、送信を終えたJavalinが閉じる
        context.result(Files.newInputStream(download.file()));
    }
    
    /**
     * 設定を保存する処理。
     */
    @FunctionalInterface
    private interface SaveAction
    {
        void save(Guild guild);
    }
    
    private void save(Context context, SaveAction action)
    {
        Guild guild = guild(context);
        action.save(guild);
        LOG.info("Settings of " + guild.getId() + " were changed on the web by " + user(context).id() + " (" + context.path() + ")");
        // 保存後の状態を返し、画面がそのまま表示を更新できるようにする
        context.json(api.read(guild, guild.getMemberById(user(context).id())));
    }
}
