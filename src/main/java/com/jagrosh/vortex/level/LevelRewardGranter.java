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
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 届いているレベルのロールのうち、メンバーがまだ持っていないものを付ける。
 */
class LevelRewardGranter
{
    private final static Logger LOG = LoggerFactory.getLogger(LevelRewardGranter.class);
    private final static String AUDIT_REASON = "Level reward";
    
    /**
     * レベルが上がったときだけでなく、チャットを数えるたびに呼ぶ。あとから追加したロールと、サーバーに入り直した人の分も付けるため。
     */
    void grantMissing(Member member, int level, List<LevelReward> rewards)
    {
        Guild guild = member.getGuild();
        rewards.stream()
                .filter(reward -> reward.level() <= level)
                .map(reward -> guild.getRoleById(reward.roleId()))
                .filter(Objects::nonNull)
                .filter(role -> !member.getRoles().contains(role))
                // 保存したあとに、Botの権限やロールの順番が変わることがある
                .filter(role -> guild.getSelfMember().hasPermission(Permission.MANAGE_ROLES) && guild.getSelfMember().canInteract(role))
                .forEach(role -> guild.addRoleToMember(member, role).reason(AUDIT_REASON).queue(added -> {}, 
                        failure -> LOG.warn("Failed to give the level role " + role.getId() + " in " + guild.getId() + ": " + failure)));
    }
}
