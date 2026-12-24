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
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildMessageChannel;

/**
 * サーバー1つ分のレベルの設定。
 *
 * @param cooldownSeconds    1回数えてから、次のチャットを数えるまでの秒数。0なら、すべてのチャットを数える
 * @param rewards            レベルの低い順
 * @param excludedChannelIds チャットを数えないチャンネル。その中のスレッドも数えない
 */
public record LevelSettings(boolean enabled, int cooldownSeconds, LevelFormula formula, LevelUpNotification notification, 
        List<LevelReward> rewards, List<Long> excludedChannelIds)
{
    public final static int MAX_COOLDOWN_SECONDS = 3600;
    /** /levels show の欄（1,024文字まで）に、全部のロールを表示できる数 */
    public final static int MAX_REWARDS = 25;
    /** /levels show の埋め込みに、全部のチャンネルを表示できる数 */
    public final static int MAX_EXCLUDED_CHANNELS = 100;
    public final static LevelSettings UNSET = new LevelSettings(false, 0, LevelFormula.DEFAULT, LevelUpNotification.NONE, List.of(), List.of());
    
    public boolean excludes(GuildMessageChannel channel)
    {
        long containerId = channel instanceof ThreadChannel thread ? thread.getParentChannel().getIdLong() : channel.getIdLong();
        return excludedChannelIds.contains(containerId);
    }
    
    public LevelSettings withEnabled(boolean changed)
    {
        return new LevelSettings(changed, cooldownSeconds, formula, notification, rewards, excludedChannelIds);
    }
    
    public LevelSettings withCooldownSeconds(int changed)
    {
        return new LevelSettings(enabled, changed, formula, notification, rewards, excludedChannelIds);
    }
    
    public LevelSettings withFormula(LevelFormula changed)
    {
        return new LevelSettings(enabled, cooldownSeconds, changed, notification, rewards, excludedChannelIds);
    }
    
    public LevelSettings withNotification(LevelUpNotification changed)
    {
        return new LevelSettings(enabled, cooldownSeconds, formula, changed, rewards, excludedChannelIds);
    }
    
    public LevelSettings withRewards(List<LevelReward> changed)
    {
        return new LevelSettings(enabled, cooldownSeconds, formula, notification, changed, excludedChannelIds);
    }
    
    public LevelSettings withExcludedChannels(List<Long> changed)
    {
        return new LevelSettings(enabled, cooldownSeconds, formula, notification, rewards, changed);
    }
}
