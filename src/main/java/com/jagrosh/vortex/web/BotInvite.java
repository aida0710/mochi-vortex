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

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import net.dv8tion.jda.api.Permission;

/**
 * Botをサーバーに追加するURL。docs/setup.md と README.md に載せているURLも、同じ権限を求める（BotInviteTestで照合する）。
 */
public class BotInvite
{
    /**
     * Botの機能に必要な権限。「管理者」は求めない。
     * チャンネルの権限を変えるコマンド（/lockdown、/setup muterole）は、拒否する権限をBot自身が持っていないと
     * Discordに断られるので、ボイスチャンネルの「接続」「発言」なども含めている。
     */
    public final static Set<Permission> PERMISSIONS = Collections.unmodifiableSet(EnumSet.of(
            Permission.KICK_MEMBERS, Permission.BAN_MEMBERS, Permission.MODERATE_MEMBERS, Permission.NICKNAME_MANAGE, 
            Permission.MANAGE_SERVER, Permission.MANAGE_ROLES, Permission.MANAGE_CHANNEL, Permission.VIEW_AUDIT_LOGS, 
            Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND, Permission.MESSAGE_SEND_IN_THREADS, 
            Permission.MESSAGE_EMBED_LINKS, Permission.MESSAGE_ATTACH_FILES, Permission.MESSAGE_HISTORY, 
            Permission.MESSAGE_ADD_REACTION, Permission.MESSAGE_MANAGE, 
            Permission.CREATE_PUBLIC_THREADS, Permission.CREATE_PRIVATE_THREADS, Permission.MANAGE_THREADS, 
            Permission.USE_EXTERNAL_APPLICATIONS, 
            Permission.VOICE_CONNECT, Permission.VOICE_SPEAK, Permission.VOICE_MOVE_OTHERS));
    
    /**
     * @param clientId BotのApplication ID
     */
    public static String url(String clientId)
    {
        return DiscordOAuth.AUTHORIZE_URL + "?client_id=" + clientId + "&scope=bot+applications.commands&permissions=" 
                + Permission.getRaw(PERMISSIONS);
    }
}
