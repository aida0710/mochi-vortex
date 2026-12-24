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
import com.jagrosh.vortex.level.LevelFormula;
import com.jagrosh.vortex.level.LevelRanking;
import com.jagrosh.vortex.level.LevelSettings;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;

/**
 * メンバー1人のレベル、EXP、順位を表示する。
 */
public class RankCommand extends PublicCommand
{
    private final static String USER_OPTION = "user";
    
    private final Vortex vortex;
    
    public RankCommand(Vortex vortex)
    {
        this.vortex = vortex;
    }

    @Override
    public SlashCommandData data()
    {
        return guildCommand("rank", "Shows the level, EXP and rank of a member")
                .addOption(OptionType.USER, USER_OPTION, "Member to show (yourself if omitted)", false);
    }

    @Override
    public void execute(SlashCommandInteractionEvent event)
    {
        Localizer t = vortex.localizer(event.getGuild());
        LevelSettings settings = vortex.getLevelSettingsService().settings(event.getGuild());
        Member member = event.getOption(USER_OPTION, event.getMember(), OptionMapping::getAsMember);
        if(!settings.enabled())
            event.reply(Replies.error(t.text("level.disabled"))).setEphemeral(true).queue();
        else if(member == null)
            event.reply(Replies.error(t.text("info.user.notMember"))).setEphemeral(true).queue();
        else
            event.replyEmbeds(embed(member, settings.formula(), t)).queue();
    }
    
    private MessageEmbed embed(Member member, LevelFormula formula, Localizer t)
    {
        LevelRanking ranking = LevelRanking.of(member.getGuild(), vortex.getDatabase().memberExp);
        LevelRanking.Entry entry = ranking.entryOf(member);
        long exp = entry == null ? 0 : entry.exp();
        int level = formula.levelOf(exp);
        String rank = entry == null ? t.text("level.rank.none") : t.text("level.rank.value", entry.rank(), ranking.size());
        return new EmbedBuilder()
                .setAuthor(member.getEffectiveName(), null, member.getEffectiveAvatarUrl())
                .setColor(member.getColor())
                .addField(t.text("level.rank.level"), String.valueOf(level), true)
                .addField("EXP", String.format("%,d", exp), true)
                .addField(t.text("level.rank.title"), rank, true)
                .setFooter(t.text("level.rank.next", level + 1, String.format("%,d", formula.requiredExp(level + 1) - exp)))
                .build();
    }
}
