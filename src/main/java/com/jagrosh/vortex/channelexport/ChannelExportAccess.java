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

import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;

/**
 * エクスポートを作れる・開ける人の決まり。
 * 「サーバー管理」の権限だけでは非公開のチャンネルは見えないので、エクスポートでも読めないようにする。
 */
public class ChannelExportAccess
{
    /**
     * @return そのチャンネルのメッセージの履歴を読める人ならtrue
     */
    public static boolean canRead(Member member, GuildChannel channel)
    {
        if(!member.hasPermission(channel, Permission.VIEW_CHANNEL, Permission.MESSAGE_HISTORY))
            return false;
        // 非公開のスレッドは、参加している人と「スレッドの管理」を持つ人にしか見えない。参加しているかは調べず、権限だけで決める
        return !(channel instanceof ThreadChannel thread) || thread.isPublic() || member.hasPermission(channel, Permission.MANAGE_THREADS);
    }
    
    /**
     * @return 作成済みのエクスポートを、一覧に表示・ダウンロード・削除できる人ならtrue。
     *         作成した本人と、管理者だけ。本人でも、作成後にチャンネルを読めなくなっていれば開けない
     */
    public static boolean canOpen(Member member, ChannelExport export)
    {
        if(member.hasPermission(Permission.ADMINISTRATOR))
            return true;
        if(member.getIdLong() != export.requesterId())
            return false;
        GuildChannel channel = member.getGuild().getGuildChannelById(export.channelId());
        // チャンネルを削除したあと（アーカイブ済みのスレッドを含む）は、権限を確かめられないので、作成した本人には開けるままにする
        return channel == null || canRead(member, channel);
    }
}
