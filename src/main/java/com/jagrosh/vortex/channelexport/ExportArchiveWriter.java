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
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import static com.jagrosh.vortex.channelexport.ArchiveHtml.escape;

/**
 * アーカイブにするディレクトリに、チャンネルごとのページと、その一覧のページを書く。
 */
public class ExportArchiveWriter
{
    public final static String INDEX_FILE = "index.html";
    public final static String STYLE_FILE = "style.css";
    private final static String STYLE_RESOURCE = "/channelexport/style.css";
    
    private final Path archiveRoot;
    private final ExportLabels labels;
    private final MessageHtml messageHtml;
    private final ArchiveBudget budget;
    private final List<StartedChannel> startedChannels = new ArrayList<>();
    
    /**
     * 書き始めたチャンネルと、その書き込み先（メッセージ数を、一覧のページに書くために持つ）。
     */
    private record StartedChannel(ExportedChannel channel, ChannelPageWriter pages) {}
    
    /**
     * @param archiveRoot アーカイブにするディレクトリ。無ければ作る
     * @param zone        投稿の日時を書くタイムゾーン
     */
    public ExportArchiveWriter(Path archiveRoot, ExportLabels labels, ZoneId zone, ArchiveBudget budget)
    {
        this.archiveRoot = archiveRoot;
        this.labels = labels;
        this.messageHtml = new MessageHtml(labels, zone);
        this.budget = budget;
        try(InputStream style = ExportArchiveWriter.class.getResourceAsStream(STYLE_RESOURCE))
        {
            if(style == null)
                throw new IllegalStateException("Missing " + STYLE_RESOURCE);
            Files.createDirectories(archiveRoot);
            Files.copy(style, archiveRoot.resolve(STYLE_FILE));
        }
        catch(IOException failure)
        {
            throw new UncheckedIOException(failure);
        }
    }
    
    /**
     * @return そのチャンネルのメッセージの書き込み先。メッセージを渡し終えたら、呼び出し側で閉じる
     */
    public ChannelPageWriter startChannel(ExportedChannel channel)
    {
        ChannelPageWriter pages = new ChannelPageWriter(archiveRoot, channel, messageHtml, labels, budget);
        startedChannels.add(new StartedChannel(channel, pages));
        return pages;
    }
    
    /**
     * 一覧のページを書く。全部のチャンネルを書き終えてから呼ぶ。
     *
     * @param unsavedFiles 保存しなかったファイルの数
     */
    public void writeIndex(ChannelExport export, String guildName, int unsavedFiles)
    {
        String title = labels.indexTitle(export.channelName());
        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html>\n<html lang=\"").append(escape(labels.languageCode())).append("\">\n<head>\n<meta charset=\"utf-8\">\n")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
                .append("<title>").append(escape(title)).append("</title>\n<link rel=\"stylesheet\" href=\"").append(STYLE_FILE).append("\">\n</head>\n<body>\n")
                .append("<header class=\"page-header\"><h1>").append(escape(title)).append("</h1></header>\n<main>\n<dl class=\"summary\">\n");
        appendSummary(html, labels.server(), guildName);
        appendSummary(html, labels.exportedAt(), messageHtml.formatTime(export.createdEpochSeconds()));
        appendSummary(html, labels.exportedBy(), export.requesterName());
        html.append("</dl>\n");
        if(unsavedFiles > 0)
            html.append("<p class=\"note\">").append(escape(labels.unsavedFiles(unsavedFiles))).append("</p>\n");
        html.append("<table>\n<thead><tr><th>").append(escape(labels.channel())).append("</th><th class=\"count\">").append(escape(labels.messages()))
                .append("</th></tr></thead>\n<tbody>\n");
        for(StartedChannel started: startedChannels)
            html.append("<tr><td><a href=\"").append(ChannelPageWriter.firstPageOf(started.channel())).append("\">")
                    .append(escape(started.channel().name())).append("</a></td><td class=\"count\">").append(started.pages().messageCount()).append("</td></tr>\n");
        html.append("</tbody>\n</table>\n</main>\n</body>\n</html>\n");
        try
        {
            Files.writeString(archiveRoot.resolve(INDEX_FILE), html, StandardCharsets.UTF_8);
        }
        catch(IOException failure)
        {
            throw new UncheckedIOException(failure);
        }
    }
    
    private static void appendSummary(StringBuilder html, String name, String value)
    {
        html.append("<dt>").append(escape(name)).append("</dt><dd>").append(escape(value)).append("</dd>\n");
    }
}
