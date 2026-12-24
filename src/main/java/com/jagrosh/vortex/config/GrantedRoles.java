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
package com.jagrosh.vortex.config;

import java.util.EnumSet;
import java.util.Set;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Role;

/**
 * 条件を満たしたメンバー（認証した人、レベルが上がった人）に、Botが自動で付けるロールの検証。
 */
public class GrantedRoles
{
    // 条件を満たせば誰でも受け取れるロールに、持たせてはいけない権限
    private final static Set<Permission> FORBIDDEN_PERMISSIONS = EnumSet.of(Permission.ADMINISTRATOR, Permission.MANAGE_SERVER, 
            Permission.MANAGE_CHANNEL, Permission.MANAGE_ROLES, Permission.MANAGE_WEBHOOKS, Permission.BAN_MEMBERS, Permission.KICK_MEMBERS, 
            Permission.MODERATE_MEMBERS, Permission.MESSAGE_MANAGE, Permission.MANAGE_THREADS, Permission.NICKNAME_MANAGE, 
            Permission.MESSAGE_MENTION_EVERYONE, Permission.VIEW_AUDIT_LOGS);
    
    public static void requireGrantable(Guild guild, Role role)
    {
        String refusal = refusalOf(guild, role);
        if(refusal != null)
            throw new InvalidSettingException(refusal, role.getName());
    }
    
    public static boolean isGrantable(Guild guild, Role role)
    {
        return refusalOf(guild, role) == null;
    }
    
    /**
     * @return 付与できない理由（{@link InvalidSettingException} のキー）。付与できるならnull
     */
    private static String refusalOf(Guild guild, Role role)
    {
        if(role.isPublicRole() || role.isManaged())
            return "grantedRoleNotAssignable";
        if(!guild.getSelfMember().canInteract(role))
            return "grantedRoleAboveBot";
        return FORBIDDEN_PERMISSIONS.stream().anyMatch(role::hasPermission) ? "grantedRoleTooPowerful" : null;
    }
}
