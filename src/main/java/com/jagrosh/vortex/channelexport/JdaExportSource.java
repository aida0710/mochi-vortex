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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.channel.attribute.IThreadContainer;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildMessageChannel;
import net.dv8tion.jda.api.requests.restaction.pagination.PaginationAction.PaginationOrder;

/**
 * Discordのチャンネルと、そのスレッドのメッセージを取得する。
 */
public class JdaExportSource implements ExportSource
{
    private final GuildChannel target;
    private final Member requester;
    private final boolean includesThreads;
    private final JdaMessageConverter converter;
    // channels() で決めた、メッセージを読むチャンネル
    private final Map<Long,GuildMessageChannel> messageChannelsById = new LinkedHashMap<>();
    
    /**
     * @param target          エクスポートするチャンネル。フォーラムのように自身がメッセージを持たないチャンネルは、スレッドだけが対象になる
     * @param requester       エクスポートを依頼した人。この人が読めないスレッドは含めない
     * @param includesThreads target のスレッドも含めるならtrue
     */
    public JdaExportSource(GuildChannel target, Member requester, boolean includesThreads, JdaMessageConverter converter)
    {
        this.target = target;
        this.requester = requester;
        this.includesThreads = includesThreads;
        this.converter = converter;
    }

    @Override
    public List<ExportedChannel> channels()
    {
        messageChannelsById.clear();
        if(target instanceof GuildMessageChannel messageChannel)
            messageChannelsById.put(target.getIdLong(), messageChannel);
        if(includesThreads && target instanceof IThreadContainer container)
            readableThreads(container).forEach(thread -> messageChannelsById.put(thread.getIdLong(), thread));
        List<ExportedChannel> channels = new ArrayList<>();
        for(GuildMessageChannel channel: messageChannelsById.values())
            channels.add(new ExportedChannel(channel.getIdLong(), channel.getName(), channel.getType().name(), 
                    channel instanceof ThreadChannel thread ? thread.getParentChannel().getName() : null));
        return channels;
    }
    
    /**
     * @return 依頼した人とBotの両方が読めるスレッド。アーカイブ済みのものも含み、作られた順
     */
    private List<ThreadChannel> readableThreads(IThreadContainer container)
    {
        // スレッドのIDは作られた順に大きくなる
        Map<Long,ThreadChannel> threadsById = new TreeMap<>();
        for(ThreadChannel thread: container.getGuild().retrieveActiveThreads().complete())
            if(thread.getParentChannel().getIdLong() == container.getIdLong())
                threadsById.put(thread.getIdLong(), thread);
        for(ThreadChannel thread: container.retrieveArchivedPublicThreadChannels())
            threadsById.put(thread.getIdLong(), thread);
        // アーカイブ済みの非公開スレッドの一覧は、「スレッドの管理」が無いと取得できない
        boolean canListPrivateThreads = container.getGuild().getSelfMember().hasPermission(container, Permission.MANAGE_THREADS)
                && requester.hasPermission(container, Permission.MANAGE_THREADS);
        if(canListPrivateThreads)
            for(ThreadChannel thread: container.retrieveArchivedPrivateThreadChannels())
                threadsById.put(thread.getIdLong(), thread);
        return threadsById.values().stream()
                .filter(thread -> ChannelExportAccess.canRead(requester, thread) && ChannelExportAccess.canRead(thread.getGuild().getSelfMember(), thread))
                .toList();
    }

    @Override
    public void forEachMessage(ExportedChannel channel, Consumer<ExportedMessage> receiver)
    {
        // cache(false): 取得済みのメッセージを持ち続けない（長いチャンネルでメモリを使い切らないため）
        for(Message message: messageChannelsById.get(channel.id()).getIterableHistory().order(PaginationOrder.FORWARD).cache(false))
            receiver.accept(converter.convert(message));
    }
}
