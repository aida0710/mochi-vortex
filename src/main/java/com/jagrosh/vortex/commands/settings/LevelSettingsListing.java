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
package com.jagrosh.vortex.commands.settings;

import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.level.LevelFormula;
import com.jagrosh.vortex.level.LevelReward;
import com.jagrosh.vortex.level.LevelSettings;
import com.jagrosh.vortex.level.LevelUpNotification;
import com.jagrosh.vortex.utils.FormatUtil;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;

/**
 * /levels が表示する、レベルの設定の一覧。
 */
class LevelSettingsListing
{
    // 計算式の例として、必要なEXPを表示するレベル。設定画面の早見表と同じ
    private final static int[] EXAMPLE_LEVELS = {1, 5, 10, 20, 50};
    
    private final Localizer t;
    
    LevelSettingsListing(Localizer t)
    {
        this.t = t;
    }
    
    /**
     * 欄（1,024文字まで）に収まらないことがある通知の文面と数えないチャンネルは、説明（4,096文字まで）に入れる。
     */
    MessageEmbed embed(LevelSettings settings)
    {
        LevelUpNotification notification = settings.notification();
        String none = t.text("display.none");
        String excluded = settings.excludedChannelIds().isEmpty() ? none : FormatUtil.mentionChannels(settings.excludedChannelIds());
        return new EmbedBuilder()
                .setDescription("**" + t.text("level.listing.message") + "**\n" + CustomMessageListing.codeBlock(notification.template(t).text()) 
                        + "\n**" + t.text("level.listing.excluded") + "**\n" + excluded)
                .addField(t.text("level.listing.state"), t.text(settings.enabled() ? "level.listing.enabled" : "level.listing.disabled"), true)
                .addField(t.text("level.listing.cooldown"), t.text("level.listing.cooldownSeconds", settings.cooldownSeconds()), true)
                .addField(t.text("level.listing.notifyChannel"), 
                        notification.channelId() == LevelUpNotification.NO_CHANNEL ? none : "<#" + notification.channelId() + ">", true)
                .addField(t.text("level.listing.formula"), formulaLines(settings.formula()), false)
                .addField(t.text("level.listing.rewards"), settings.rewards().isEmpty() ? none 
                        : settings.rewards().stream().map(this::rewardLine).collect(Collectors.joining("\n")), false)
                .addField(t.text("level.listing.previousRewards"), 
                        t.text(settings.removesPreviousRewards() ? "level.listing.previousRewardsRemoved" : "level.listing.previousRewardsKept"), false)
                .build();
    }
    
    private String formulaLines(LevelFormula formula)
    {
        return t.text("level.listing.formulaValue", formula.squareCoefficient(), formula.linearCoefficient()) + "\n" 
                + IntStream.of(EXAMPLE_LEVELS)
                        .mapToObj(level -> t.text("level.listing.example", level, String.format("%,d", formula.requiredExp(level))))
                        .collect(Collectors.joining(" / "));
    }
    
    private String rewardLine(LevelReward reward)
    {
        return t.text("level.levelName", reward.level()) + ": <@&" + reward.roleId() + ">";
    }
}
