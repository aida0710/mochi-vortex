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
import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
    private final static int MINUTES_PER_HOUR = 60;
    private final static int MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR;
    private final static int SECONDS_PER_MINUTE = 60;
    // 設定画面の入力欄と同じ書き方（30m、12h、7d、単位を省くと分）。web/src/config/duration.ts の parseMinutes と同じ
    private final static Pattern DURATION = Pattern.compile("(\\d{1,9})\\s*(m|h|d|分|時間|日)?");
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
     * @return 分。0なら無効
     */
    static int parseMinutes(String duration)
    {
        Matcher matcher = DURATION.matcher(duration.trim().toLowerCase());
        if(!matcher.matches())
            throw new InvalidSettingException("invalidTime");
        long amount = Long.parseLong(matcher.group(1));
        String unit = matcher.group(2) == null ? "m" : matcher.group(2);
        long result = switch(unit)
        {
            case "h", "時間" -> amount * MINUTES_PER_HOUR;
            case "d", "日" -> amount * MINUTES_PER_DAY;
            default -> amount;
        };
        // 上限を大きく超える値も int に収め、保存のときに範囲外として断る
        return (int)Math.min(result, Integer.MAX_VALUE);
    }
    
    /**
     * @param enabled 有効な制限と、禁止する時間（分）
     */
    private static String describe(Map<NewMemberRestriction, Integer> enabled, boolean isChanged, Localizer t)
    {
        String heading = t.text(isChanged ? "newMember.command.changed" : "newMember.command.current");
        if(enabled.isEmpty())
            return heading + "\n" + t.text("newMember.command.none");
        return heading + "\n" + enabled.entrySet().stream()
                .map(entry -> t.text("newMember.command.line", t.text("newMember.name." + entry.getKey().key), 
                        FormatUtil.secondsToTime(entry.getValue() * SECONDS_PER_MINUTE, t)))
                .collect(Collectors.joining("\n"));
    }
}
