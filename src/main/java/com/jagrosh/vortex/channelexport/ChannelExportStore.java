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
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.json.JSONObject;

/**
 * 終わったエクスポート（完了・失敗）の状態とZIPファイルを、サーバーごとのディレクトリに保存する。
 */
public class ChannelExportStore
{
    private final static String STATE_SUFFIX = ".json";
    private final static String ARCHIVE_SUFFIX = ".zip";
    private final static String ARCHIVES_DIRECTORY = "archives";
    private final static String WORKSPACES_DIRECTORY = "work";
    private final static int ID_BYTES = 16;
    // エクスポートのIDの形。URLで受け取った値をファイル名に使う前に、この形かを確かめる
    private final static Pattern ID_PATTERN = Pattern.compile("[0-9a-f]{" + ID_BYTES * 2 + "}");
    
    private final Path directory;
    private final SecureRandom random = new SecureRandom();
    
    /**
     * @param directory エクスポートを置くディレクトリ
     */
    public ChannelExportStore(Path directory)
    {
        this.directory = directory;
    }
    
    /**
     * @return 推測できない、新しいエクスポートのID
     */
    public String newId()
    {
        byte[] bytes = new byte[ID_BYTES];
        random.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
    
    /**
     * @return 作成中のエクスポートのファイルを置くディレクトリ。ZIPにしたあとで消す
     */
    public Path workspaceOf(ChannelExport export)
    {
        return directory.resolve(WORKSPACES_DIRECTORY).resolve(export.id());
    }
    
    /**
     * 前回の起動で作成中のまま残ったファイルを消す（作成中のエクスポートは、Botを止めると続きから再開できない）。
     */
    public void deleteWorkspaces()
    {
        deleteRecursively(directory.resolve(WORKSPACES_DIRECTORY));
    }
    
    public void deleteWorkspace(ChannelExport export)
    {
        deleteRecursively(workspaceOf(export));
    }
    
    public Path archiveOf(ChannelExport export)
    {
        return guildDirectory(export.guildId()).resolve(export.id() + ARCHIVE_SUFFIX);
    }
    
    public synchronized void save(ChannelExport export)
    {
        try
        {
            Files.createDirectories(guildDirectory(export.guildId()));
            Files.writeString(stateFile(export), export.toJson().toString(), StandardCharsets.UTF_8);
        }
        catch(IOException failure)
        {
            throw new UncheckedIOException(failure);
        }
    }
    
    /**
     * @return そのサーバーの終わったエクスポート。新しいものが先
     */
    public synchronized List<ChannelExport> list(long guildId)
    {
        return list(guildDirectory(guildId));
    }
    
    public synchronized Optional<ChannelExport> find(long guildId, String id)
    {
        if(!ID_PATTERN.matcher(id).matches())
            return Optional.empty();
        Path stateFile = guildDirectory(guildId).resolve(id + STATE_SUFFIX);
        return Files.isRegularFile(stateFile) ? Optional.of(read(stateFile)) : Optional.empty();
    }
    
    public synchronized void delete(ChannelExport export)
    {
        try
        {
            Files.deleteIfExists(archiveOf(export));
            Files.deleteIfExists(stateFile(export));
        }
        catch(IOException failure)
        {
            throw new UncheckedIOException(failure);
        }
    }
    
    /**
     * @param createdBeforeEpochSeconds この時刻より前に依頼されたエクスポートを消す
     */
    public synchronized void deleteCreatedBefore(long createdBeforeEpochSeconds)
    {
        for(Path guildDirectory: children(directory.resolve(ARCHIVES_DIRECTORY)))
            for(ChannelExport export: list(guildDirectory))
                if(export.createdEpochSeconds() < createdBeforeEpochSeconds)
                    delete(export);
    }
    
    /**
     * @return 全サーバーのZIPファイルの大きさの合計
     */
    public synchronized long storedBytes()
    {
        long total = 0;
        for(Path guildDirectory: children(directory.resolve(ARCHIVES_DIRECTORY)))
            for(ChannelExport export: list(guildDirectory))
                total += export.sizeBytes();
        return total;
    }
    
    private Path guildDirectory(long guildId)
    {
        return directory.resolve(ARCHIVES_DIRECTORY).resolve(Long.toUnsignedString(guildId));
    }
    
    private Path stateFile(ChannelExport export)
    {
        return guildDirectory(export.guildId()).resolve(export.id() + STATE_SUFFIX);
    }
    
    private static List<ChannelExport> list(Path guildDirectory)
    {
        return children(guildDirectory).stream()
                .filter(file -> file.getFileName().toString().endsWith(STATE_SUFFIX))
                .map(ChannelExportStore::read)
                .sorted(Comparator.comparingLong(ChannelExport::createdEpochSeconds).reversed())
                .toList();
    }
    
    private static List<Path> children(Path parent)
    {
        if(!Files.isDirectory(parent))
            return List.of();
        try(Stream<Path> found = Files.list(parent))
        {
            return found.toList();
        }
        catch(IOException failure)
        {
            throw new UncheckedIOException(failure);
        }
    }
    
    private static ChannelExport read(Path stateFile)
    {
        try
        {
            return ChannelExport.fromJson(new JSONObject(Files.readString(stateFile, StandardCharsets.UTF_8)));
        }
        catch(IOException failure)
        {
            throw new UncheckedIOException(failure);
        }
    }
    
    /**
     * ディレクトリを、中身ごと消す。無ければ何もしない。
     */
    private static void deleteRecursively(Path directory)
    {
        if(!Files.exists(directory))
            return;
        try(Stream<Path> found = Files.walk(directory))
        {
            // 中のファイルを先に消すために、深いパスから並べる
            for(Path path: found.sorted(Comparator.reverseOrder()).toList())
                Files.delete(path);
        }
        catch(IOException failure)
        {
            throw new UncheckedIOException(failure);
        }
    }
}
