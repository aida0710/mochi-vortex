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
package com.jagrosh.vortex.commands.general;

import com.jagrosh.vortex.Vortex;
import com.jagrosh.vortex.commands.PublicCommand;
import com.jagrosh.vortex.commands.Replies;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.level.LevelRanking;
import com.jagrosh.vortex.level.LevelSettings;
import java.util.List;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;

/**
 * EXPの多いメンバーを、順位の順に表示する。
 */
public class LeaderboardCommand extends PublicCommand
{
    private final static int SHOWN_MEMBERS = 10;
    
    private final Vortex vortex;
    
    public LeaderboardCommand(Vortex vortex)
    {
        this.vortex = vortex;
    }

    @Override
    public SlashCommandData data()
    {
        return guildCommand("leaderboard", "Shows the members with the most EXP");
    }

    @Override
    public void execute(SlashCommandInteractionEvent event)
    {
        Guild guild = event.getGuild();
        Localizer t = vortex.localizer(guild);
        LevelSettings settings = vortex.getLevelSettingsService().settings(guild);
        if(!settings.enabled())
        {
            event.reply(Replies.error(t.text("level.disabled"))).setEphemeral(true).queue();
            return;
        }
        List<LevelRanking.Entry> top = LevelRanking.of(guild, vortex.getDatabase().memberExp).top(SHOWN_MEMBERS);
        // 埋め込みの中のメンションは名前として表示されるだけで、通知は届かない
        String lines = top.stream()
                .map(entry -> t.text("level.leaderboard.line", entry.rank(), entry.member().getAsMention(), 
                        settings.formula().levelOf(entry.exp()), String.format("%,d", entry.exp())))
                .collect(Collectors.joining("\n"));
        event.replyEmbeds(new EmbedBuilder()
                .setTitle(t.text("level.leaderboard.title"))
                .setDescription(lines.isEmpty() ? t.text("level.leaderboard.empty") : lines)
                .setColor(guild.getSelfMember().getColor())
                .build()).queue();
    }
}
