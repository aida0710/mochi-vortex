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
package com.jagrosh.vortex.level;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * メンバーのロールを、レベルに合わせて付け外しする。
 */
class LevelRewardUpdater
{
    private final static Logger LOG = LoggerFactory.getLogger(LevelRewardUpdater.class);
    private final static String AUDIT_REASON = "Level reward";
    
    /**
     * レベルが上がったときだけでなく、チャットを数えるたびに呼ぶ。あとから変えた設定と、サーバーに入り直した人にも合わせるため。
     */
    void update(Member member, int level, LevelSettings settings)
    {
        Guild guild = member.getGuild();
        List<Role> missing = roles(guild, settings.rewardsAt(level), role -> !member.getRoles().contains(role));
        List<Role> previous = roles(guild, settings.previousRewardsAt(level), member.getRoles()::contains);
        if(missing.isEmpty())
        {
            remove(member, previous);
            return;
        }
        // 付けられないロールがあったときに、前のロールまで失わないよう、全部付けられてから外す
        AtomicInteger remaining = new AtomicInteger(missing.size());
        missing.stream().filter(role -> canChange(guild, role)).forEach(role -> guild.addRoleToMember(member, role).reason(AUDIT_REASON).queue(
                added -> 
                {
                    if(remaining.decrementAndGet() == 0)
                        remove(member, previous);
                }, 
                failure -> LOG.warn("Failed to give the level role " + role.getId() + " in " + guild.getId() + ": " + failure)));
    }
    
    private static List<Role> roles(Guild guild, List<LevelReward> rewards, Predicate<Role> filter)
    {
        return rewards.stream().map(reward -> guild.getRoleById(reward.roleId())).filter(Objects::nonNull).filter(filter).collect(Collectors.toList());
    }
    
    private static void remove(Member member, List<Role> roles)
    {
        Guild guild = member.getGuild();
        roles.stream().filter(role -> canChange(guild, role)).forEach(role -> guild.removeRoleFromMember(member, role).reason(AUDIT_REASON).queue(
                removed -> {}, 
                failure -> LOG.warn("Failed to remove the level role " + role.getId() + " in " + guild.getId() + ": " + failure)));
    }
    
    /**
     * 保存したあとに、Botの権限やロールの順番が変わることがある。
     */
    private static boolean canChange(Guild guild, Role role)
    {
        return guild.getSelfMember().hasPermission(Permission.MANAGE_ROLES) && guild.getSelfMember().canInteract(role);
    }
}
