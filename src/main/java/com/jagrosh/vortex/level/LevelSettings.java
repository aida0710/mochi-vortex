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
import java.util.stream.Collectors;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildMessageChannel;

/**
 * サーバー1つ分のレベルの設定。
 *
 * @param cooldownSeconds        1回数えてから、次のチャットを数えるまでの秒数。0なら、すべてのチャットを数える
 * @param rewards                レベルの低い順
 * @param removesPreviousRewards 上のレベルのロールを付けたら、それより下のレベルのロールを外すならtrue
 * @param excludedChannelIds     チャットを数えないチャンネル。その中のスレッドも数えない
 */
public record LevelSettings(boolean enabled, int cooldownSeconds, LevelFormula formula, LevelUpNotification notification, 
        List<LevelReward> rewards, boolean removesPreviousRewards, List<Long> excludedChannelIds)
{
    public final static int MAX_COOLDOWN_SECONDS = 3600;
    /** /levels show の欄（1,024文字まで）に、全部のロールを表示できる数 */
    public final static int MAX_REWARDS = 25;
    /** /levels show の埋め込みに、全部のチャンネルを表示できる数 */
    public final static int MAX_EXCLUDED_CHANNELS = 100;
    public final static LevelSettings UNSET = new LevelSettings(false, 0, LevelFormula.DEFAULT, LevelUpNotification.NONE, List.of(), false, List.of());
    
    public boolean excludes(GuildMessageChannel channel)
    {
        long containerId = channel instanceof ThreadChannel thread ? thread.getParentChannel().getIdLong() : channel.getIdLong();
        return excludedChannelIds.contains(containerId);
    }
    
    /**
     * @return このレベルのメンバーに付けるロール
     */
    public List<LevelReward> rewardsAt(int level)
    {
        List<LevelReward> reached = reachedRewards(level);
        if(!removesPreviousRewards || reached.isEmpty())
            return reached;
        int highest = reached.get(reached.size() - 1).level();
        return reached.stream().filter(reward -> reward.level() == highest).collect(Collectors.toList());
    }
    
    /**
     * @return このレベルのメンバーから外すロール。前のロールを残す設定なら空
     */
    public List<LevelReward> previousRewardsAt(int level)
    {
        List<LevelReward> current = rewardsAt(level);
        return reachedRewards(level).stream().filter(reward -> !current.contains(reward)).collect(Collectors.toList());
    }
    
    private List<LevelReward> reachedRewards(int level)
    {
        return rewards.stream().filter(reward -> reward.level() <= level).collect(Collectors.toList());
    }
    
    public LevelSettings withEnabled(boolean changed)
    {
        return new LevelSettings(changed, cooldownSeconds, formula, notification, rewards, removesPreviousRewards, excludedChannelIds);
    }
    
    public LevelSettings withCooldownSeconds(int changed)
    {
        return new LevelSettings(enabled, changed, formula, notification, rewards, removesPreviousRewards, excludedChannelIds);
    }
    
    public LevelSettings withFormula(LevelFormula changed)
    {
        return new LevelSettings(enabled, cooldownSeconds, changed, notification, rewards, removesPreviousRewards, excludedChannelIds);
    }
    
    public LevelSettings withNotification(LevelUpNotification changed)
    {
        return new LevelSettings(enabled, cooldownSeconds, formula, changed, rewards, removesPreviousRewards, excludedChannelIds);
    }
    
    public LevelSettings withRewards(List<LevelReward> changed)
    {
        return new LevelSettings(enabled, cooldownSeconds, formula, notification, changed, removesPreviousRewards, excludedChannelIds);
    }
    
    public LevelSettings withRemovesPreviousRewards(boolean changed)
    {
        return new LevelSettings(enabled, cooldownSeconds, formula, notification, rewards, changed, excludedChannelIds);
    }
    
    public LevelSettings withExcludedChannels(List<Long> changed)
    {
        return new LevelSettings(enabled, cooldownSeconds, formula, notification, rewards, removesPreviousRewards, changed);
    }
}
