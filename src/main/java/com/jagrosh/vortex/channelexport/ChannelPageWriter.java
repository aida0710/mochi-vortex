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

import com.jagrosh.vortex.channelexport.ExportedMessage.Reply;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import static com.jagrosh.vortex.channelexport.ArchiveHtml.escape;

/**
 * チャンネル1つ分のメッセージを、アーカイブのページ（HTML）とデータ（JSON）に書く。
 * メッセージは古い順に1件ずつ受け取り、全部をメモリに持たない。
 */
public class ChannelPageWriter implements AutoCloseable
{
    public final static String PAGES_DIRECTORY = "pages";
    public final static String DATA_DIRECTORY = "data";
    // 1ページのメッセージ数。画像の多いチャンネルでも、ブラウザで開ける大きさにする
    private final static int MESSAGES_PER_PAGE = 500;
    private final static int FIRST_PAGE = 1;
    
    private final Path archiveRoot;
    private final ExportedChannel channel;
    private final MessageHtml messageHtml;
    private final ExportLabels labels;
    private final ArchiveBudget budget;
    private final BufferedWriter data;
    // 各ページの先頭のメッセージのID。返信先がどのページにあるかを調べるのに使う
    private final List<Long> firstMessageIdOfPages = new ArrayList<>();
    // まだファイルに書いていないページの中身。次のページがあるかが分かってから書く
    private final StringBuilder pendingMessages = new StringBuilder();
    private int pendingMessageCount;
    private long messageCount;
    
    /**
     * @param archiveRoot アーカイブにするディレクトリ
     */
    public ChannelPageWriter(Path archiveRoot, ExportedChannel channel, MessageHtml messageHtml, ExportLabels labels, ArchiveBudget budget)
    {
        this.archiveRoot = archiveRoot;
        this.channel = channel;
        this.messageHtml = messageHtml;
        this.labels = labels;
        this.budget = budget;
        try
        {
            Files.createDirectories(archiveRoot.resolve(PAGES_DIRECTORY));
            Files.createDirectories(archiveRoot.resolve(DATA_DIRECTORY));
            data = Files.newBufferedWriter(archiveRoot.resolve(dataFileOf(channel)), StandardCharsets.UTF_8);
            writeData("{\"channel\":" + ExportJson.channel(channel) + ",\"messages\":[");
        }
        catch(IOException failure)
        {
            throw new UncheckedIOException(failure);
        }
    }
    
    /**
     * @return アーカイブの中の、そのチャンネルの最初のページの場所
     */
    public static String firstPageOf(ExportedChannel channel)
    {
        return PAGES_DIRECTORY + "/" + pageFileOf(channel, FIRST_PAGE);
    }
    
    /**
     * @return アーカイブの中の、そのチャンネルのデータ（JSON）の場所
     */
    public static String dataFileOf(ExportedChannel channel)
    {
        return DATA_DIRECTORY + "/" + Long.toUnsignedString(channel.id()) + ".json";
    }
    
    private static String pageFileOf(ExportedChannel channel, int page)
    {
        return String.format(Locale.ROOT, "%s-%04d.html", Long.toUnsignedString(channel.id()), page);
    }
    
    public void add(ExportedMessage message)
    {
        try
        {
            if(pendingMessageCount == MESSAGES_PER_PAGE)
                writePendingPage(true);
            if(pendingMessageCount == 0)
                firstMessageIdOfPages.add(message.id());
            pendingMessages.append(messageHtml.render(message, message.reply() == null ? null : hrefOf(message.reply())));
            pendingMessageCount++;
            writeData((messageCount == 0 ? "\n" : ",\n") + ExportJson.message(message));
            messageCount++;
        }
        catch(IOException failure)
        {
            throw new UncheckedIOException(failure);
        }
    }
    
    public long messageCount()
    {
        return messageCount;
    }
    
    /**
     * 最後のページとデータを書き終える。メッセージが1件も無いチャンネルでも、その旨を書いたページを1つ作る。
     */
    @Override
    public void close()
    {
        try
        {
            if(firstMessageIdOfPages.isEmpty())
                pendingMessages.append("<p class=\"note\">").append(escape(labels.noMessages())).append("</p>\n");
            writePendingPage(false);
            writeData("\n]}\n");
            data.close();
        }
        catch(IOException failure)
        {
            throw new UncheckedIOException(failure);
        }
    }
    
    private void writeData(String json) throws IOException
    {
        data.write(json);
        budget.use(json.getBytes(StandardCharsets.UTF_8).length);
    }
    
    /**
     * @return このチャンネルのページの中での、返信先へのリンク先。返信先がこのチャンネルの最初のメッセージより古ければnull
     */
    private String hrefOf(Reply reply)
    {
        // メッセージのIDは投稿の順に大きくなるので、返信先のIDを超えない最後のページを選ぶ
        int page = 0;
        while(page < firstMessageIdOfPages.size() && Long.compareUnsigned(firstMessageIdOfPages.get(page), reply.messageId()) <= 0)
            page++;
        return page == 0 ? null : pageFileOf(channel, page) + "#" + MessageHtml.anchorOf(reply.messageId());
    }
    
    private void writePendingPage(boolean hasNextPage) throws IOException
    {
        int page = Math.max(FIRST_PAGE, firstMessageIdOfPages.size());
        String title = (channel.isThread() ? channel.parentName() + " › " : "") + channel.name();
        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html>\n<html lang=\"").append(escape(labels.languageCode())).append("\">\n<head>\n<meta charset=\"utf-8\">\n")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
                .append("<title>").append(escape(title)).append("</title>\n")
                .append("<link rel=\"stylesheet\" href=\"../").append(ExportArchiveWriter.STYLE_FILE).append("\">\n</head>\n<body>\n")
                .append("<header class=\"page-header\"><a href=\"../").append(ExportArchiveWriter.INDEX_FILE).append("\">").append(escape(labels.index()))
                .append("</a><h1>").append(escape(title)).append("</h1></header>\n");
        String pager = pager(page, hasNextPage);
        html.append(pager).append("<main>\n").append(pendingMessages).append("</main>\n").append(pager).append("</body>\n</html>\n");
        byte[] bytes = html.toString().getBytes(StandardCharsets.UTF_8);
        Files.write(archiveRoot.resolve(PAGES_DIRECTORY).resolve(pageFileOf(channel, page)), bytes);
        budget.use(bytes.length);
        pendingMessages.setLength(0);
        pendingMessageCount = 0;
    }
    
    /**
     * @return 前後のページへのリンク。1ページだけのチャンネルでは空
     */
    private String pager(int page, boolean hasNextPage)
    {
        if(page == FIRST_PAGE && !hasNextPage)
            return "";
        StringBuilder pager = new StringBuilder("<nav class=\"pager\">");
        if(page > FIRST_PAGE)
            pager.append("<a href=\"").append(pageFileOf(channel, page - 1)).append("\">").append(escape(labels.previousPage())).append("</a>");
        pager.append("<span>").append(escape(labels.page(page))).append("</span>");
        if(hasNextPage)
            pager.append("<a href=\"").append(pageFileOf(channel, page + 1)).append("\">").append(escape(labels.nextPage())).append("</a>");
        return pager.append("</nav>\n").toString();
    }
}
