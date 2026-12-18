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
package com.jagrosh.vortex.commands.automod;

import com.jagrosh.vortex.automod.NewMemberRestriction;
import com.jagrosh.vortex.config.GuildConfigService;
import com.jagrosh.vortex.config.InvalidSettingException;
import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.utils.FormatUtil;
import com.jagrosh.vortex.utils.OtherUtil;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandData;

/**
 * /automod newmembers: 参加してから一定の時間、メッセージ・リンク・添付ファイル・メンションを禁止する設定。
 * 設定画面の「新規メンバーの制限」と同じ。省いた制限は今の時間のまま、引数が無ければ今の設定を表示する。
 */
final class NewMemberRestrictionsSubcommand
{
    final static String NAME = "newmembers";
    private final static int SECONDS_PER_MINUTE = 60;
    // 引数の説明（英語。日本語訳は command_descriptions_ja.properties）
    private final static Map<NewMemberRestriction, String> OPTION_DESCRIPTIONS = new EnumMap<>(Map.of(
            NewMemberRestriction.MESSAGES, "How long after joining all messages are blocked (e.g. 30m, 12h, 7d; 0 to turn off)",
            NewMemberRestriction.LINKS, "How long after joining links are blocked (e.g. 30m, 12h, 7d; 0 to turn off)",
            NewMemberRestriction.ATTACHMENTS, "How long after joining attachments are blocked (e.g. 30m, 12h, 7d; 0 to turn off)",
            NewMemberRestriction.MENTIONS, "How long after joining mentions are blocked (e.g. 30m, 12h, 7d; 0 to turn off)"));
    
    private NewMemberRestrictionsSubcommand() {}
    
    static SubcommandData data()
    {
        SubcommandData subcommand = new SubcommandData(NAME, "Blocks messages, links, attachments or mentions for a while after members join");
        for(NewMemberRestriction restriction: NewMemberRestriction.values())
            subcommand.addOption(OptionType.STRING, restriction.key, OPTION_DESCRIPTIONS.get(restriction), false);
        return subcommand;
    }
    
    /**
     * @return 応答の文（変えたあとの設定）
     */
    static String execute(SlashCommandInteractionEvent event, GuildConfigService config, Localizer t)
    {
        Guild guild = event.getGuild();
        Map<NewMemberRestriction, Integer> minutes = new EnumMap<>(NewMemberRestriction.class);
        minutes.putAll(config.newMemberRestrictions(guild));
        boolean isChanged = false;
        for(NewMemberRestriction restriction: NewMemberRestriction.values())
        {
            String duration = event.getOption(restriction.key, OptionMapping::getAsString);
            if(duration == null)
                continue;
            minutes.put(restriction, parseMinutes(duration));
            isChanged = true;
        }
        if(isChanged)
            config.replaceNewMemberRestrictions(guild, minutes);
        return describe(config.newMemberRestrictions(guild), isChanged, t);
    }
    
    /**
     * ほかのコマンド（/punishment など）と同じく OtherUtil.parseTime で読む。単位を省くと秒で、1分に満たない時間は1分にする。
     *
     * @return 分。0なら無効
     */
    static int parseMinutes(String duration)
    {
        int seconds = OtherUtil.parseTime(duration);
        if(seconds < 0)
            throw new InvalidSettingException("invalidTime");
        return seconds == 0 ? 0 : Math.max(1, seconds / SECONDS_PER_MINUTE);
    }
    
    /**
     * @param enabled 有効な制限と、禁止する時間（分）
     */
    private static String describe(Map<NewMemberRestriction, Integer> enabled, boolean isChanged, Localizer t)
    {
        String heading = t.text(isChanged ? "newMember.command.changed" : "newMember.command.current");
        if(enabled.isEmpty())
            return heading + "\n" + t.text("newMember.command.none");
        // 表示の順を、設定画面の並びにそろえる
        return heading + "\n" + Arrays.stream(NewMemberRestriction.values())
                .filter(enabled::containsKey)
                .map(restriction -> t.text("newMember.command.line", t.text("newMember.name." + restriction.key), 
                        FormatUtil.secondsToTime(enabled.get(restriction) * (long)SECONDS_PER_MINUTE, t)))
                .collect(Collectors.joining("\n"));
    }
}
