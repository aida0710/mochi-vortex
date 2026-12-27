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
package com.jagrosh.vortex.channelexport;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * DiscordのCDNにあるファイルを取得して、アーカイブのディレクトリに保存する。
 */
public class DiscordMediaSaver implements MediaSaver
{
    private final static Logger LOG = LoggerFactory.getLogger(DiscordMediaSaver.class);
    // DiscordのCDNと、外部の画像をDiscordが中継するサーバー。メッセージに書かれた任意のURLには接続しない
    // （接続先にBotのIPアドレスを知らせず、内部のネットワークにも接続させないため）
    private final static Pattern DISCORD_CDN_HOST = Pattern.compile("cdn\\.discordapp\\.com|media\\.discordapp\\.net|images-ext-\\d+\\.discordapp\\.net");
    private final static int CONNECT_TIMEOUT_MILLIS = 10_000;
    // 応答が止まった接続を待つ時間の上限
    private final static int READ_TIMEOUT_MILLIS = 30_000;
    private final static int HTTP_OK = 200;
    private final static int COPY_BUFFER_BYTES = 64 * 1024;
    // 同じ名前のファイルを区別するために、名前の前に付けるハッシュの文字数
    private final static int NAME_HASH_LENGTH = 12;
    private final static String USER_AGENT = "MochiVortex (channel export)";
    
    private final Path archiveRoot;
    private final ArchiveBudget budget;
    // 取得済みのファイルの保存先。同じアバターや画像を、メッセージのたびに取得しない
    private final Map<String,String> savedPathsByLocation = new HashMap<>();
    // 保存できなかったファイルの場所。同じアバターを、メッセージのたびに取得し直さない（容量を使い切ったあとに、取得を繰り返さないため）
    private final Set<String> unsavedLocations = new HashSet<>();
    
    /**
     * @param archiveRoot アーカイブにするディレクトリ
     */
    public DiscordMediaSaver(Path archiveRoot, ArchiveBudget budget)
    {
        this.archiveRoot = archiveRoot;
        this.budget = budget;
    }
    
    /**
     * @return 保存できなかったファイルの数
     */
    public int unsavedCount()
    {
        return unsavedLocations.size();
    }

    @Override
    public ArchivedFile save(RemoteFile file)
    {
        URI location = discordCdnLocation(file.url());
        if(location == null)
            return unsaved(file, file.url());
        // 添付ファイルのURLの ? 以降は、取得のたびに変わる署名なので、同じファイルかどうかの判定には使わない
        String locationKey = location.getHost() + location.getPath();
        String savedPath = savedPathsByLocation.get(locationKey);
        if(savedPath != null)
            return new ArchivedFile(file.url(), savedPath);
        if(unsavedLocations.contains(locationKey) || file.expectedBytes() > budget.remainingBytes())
            return unsaved(file, locationKey);
        String path = file.directory() + "/" + shortHash(locationKey) + "-" + ArchiveFileNames.sanitize(file.fileName());
        try
        {
            download(location, archiveRoot.resolve(path));
        }
        catch(IOException failure)
        {
            LOG.debug("Could not save " + locationKey + ": " + failure);
            return unsaved(file, locationKey);
        }
        savedPathsByLocation.put(locationKey, path);
        return new ArchivedFile(file.url(), path);
    }
    
    /**
     * @param locationKey 同じファイルを見分ける名前
     */
    private ArchivedFile unsaved(RemoteFile file, String locationKey)
    {
        unsavedLocations.add(locationKey);
        return new ArchivedFile(file.url(), null);
    }
    
    /**
     * @return DiscordのCDNのHTTPSのURLなら、そのURI。それ以外はnull
     */
    static URI discordCdnLocation(String url)
    {
        URI location;
        try
        {
            location = URI.create(url);
        }
        catch(IllegalArgumentException notAUrl)
        {
            return null;
        }
        boolean isDiscordCdn = "https".equals(location.getScheme()) && location.getHost() != null 
                && DISCORD_CDN_HOST.matcher(location.getHost()).matches() && location.getPort() == -1 && location.getUserInfo() == null;
        return isDiscordCdn ? location : null;
    }
    
    private void download(URI location, Path target) throws IOException
    {
        HttpURLConnection connection = (HttpURLConnection) location.toURL().openConnection();
        // 転送先はDiscordのCDNとは限らないので、たどらない
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(CONNECT_TIMEOUT_MILLIS);
        connection.setReadTimeout(READ_TIMEOUT_MILLIS);
        connection.setRequestProperty("User-Agent", USER_AGENT);
        try
        {
            if(connection.getResponseCode() != HTTP_OK)
                throw new IOException("HTTP " + connection.getResponseCode());
            if(connection.getContentLengthLong() > budget.remainingBytes())
                throw new IOException("larger than the remaining budget");
            Files.createDirectories(target.getParent());
            copyWithinBudget(connection, target);
        }
        finally
        {
            connection.disconnect();
        }
    }
    
    /**
     * 応答の本文をファイルに書く。残りの量を超えたら、書きかけのファイルを消して失敗にする。
     */
    private void copyWithinBudget(HttpURLConnection connection, Path target) throws IOException
    {
        long writtenBytes = 0;
        try(InputStream body = connection.getInputStream(); OutputStream file = Files.newOutputStream(target))
        {
            byte[] buffer = new byte[COPY_BUFFER_BYTES];
            for(int read = body.read(buffer); read >= 0; read = body.read(buffer))
            {
                if(!budget.tryUse(read))
                    throw new IOException("larger than the remaining budget");
                writtenBytes += read;
                file.write(buffer, 0, read);
            }
        }
        catch(IOException failure)
        {
            budget.giveBack(writtenBytes);
            Files.deleteIfExists(target);
            throw failure;
        }
    }
    
    private static String shortHash(String text)
    {
        try
        {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, NAME_HASH_LENGTH);
        }
        catch(NoSuchAlgorithmException impossible)
        {
            throw new IllegalStateException(impossible);
        }
    }
}
