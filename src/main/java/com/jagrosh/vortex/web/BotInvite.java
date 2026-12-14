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

import net.dv8tion.jda.api.Permission;

/**
 * Botをサーバーに追加するURL。docs/setup.md と README.md に載せているURLも、同じ権限を求める（BotInviteTestで照合する）。
 */
public class BotInvite
{
    /**
     * 個別の権限では、非公開のチャンネルがAutoModとログの対象から外れ、/setup muterole も失敗する。
     * サーバーごとに権限を調整しなくても全機能が動くように、「管理者」を求める。
     */
    public final static Permission PERMISSION = Permission.ADMINISTRATOR;
    
    /**
     * @param clientId BotのApplication ID
     */
    public static String url(String clientId)
    {
        return DiscordOAuth.AUTHORIZE_URL + "?client_id=" + clientId + "&scope=bot+applications.commands&permissions=" 
                + PERMISSION.getRawValue();
    }
}
