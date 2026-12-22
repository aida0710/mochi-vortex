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

import com.jagrosh.vortex.Action;
import com.jagrosh.vortex.config.GuildConfigService.Punishment;
import java.util.List;

/**
 * 推奨設定。まだ設定されていない項目だけを埋め、サーバーが自分で決めた値は変えない。
 */
public class RecommendedSettings
{
    private final static int MINUTES_PER_HOUR = 60;
    private final static int MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR;
    
    // 誤検出でも取り返しがつくよう、BANは入れない。1回の軽い違反（ストライク1〜2）では処罰せず、詐欺サイトのリンク（ストライク3）は1回でミュートする
    private final static List<Punishment> PUNISHMENTS = List.of(
            new Punishment(3, Action.MUTE, 10),
            new Punishment(5, Action.MUTE, MINUTES_PER_HOUR),
            new Punishment(7, Action.MUTE, MINUTES_PER_DAY),
            new Punishment(10, Action.KICK, 0));
    
    private final static int INVITE_STRIKES = 2;
    private final static int REFERRAL_STRIKES = 3;
    private final static int COPYPASTA_STRIKES = 1;
    private final static int DUPLICATE_STRIKES = 1;
    private final static int DUPLICATE_DELETE_THRESHOLD = 2;
    private final static int DUPLICATE_STRIKE_THRESHOLD = 4;
    private final static int MAX_MENTIONS = 10;
    private final static int MAX_ROLE_MENTIONS = 4;
    private final static int MAX_LINES = 10;
    private final static int RAID_JOINS = 10;
    private final static int RAID_SECONDS = 10;
    private final static String DEHOIST_CHARACTER = "!";
    
    private RecommendedSettings() {}
    
    /**
     * @return 処罰が1つも無ければ推奨の処罰。1つでもあれば current のまま（基準が混ざらないよう、足りない分を補うことはしない）
     */
    public static List<Punishment> fillInPunishments(List<Punishment> current)
    {
        return current.isEmpty() ? PUNISHMENTS : current;
    }
    
    /**
     * @return current の無効なルールを推奨値で有効にしたもの。@everyone の使用とリンクの転送先の検査は、推奨に含めない
     */
    public static AutomodConfig fillInAutomod(AutomodConfig current)
    {
        AutomodConfig filled = current;
        if(current.inviteStrikes() == 0)
            filled = filled.withInviteStrikes(INVITE_STRIKES);
        if(current.referralStrikes() == 0)
            filled = filled.withReferralStrikes(REFERRAL_STRIKES);
        if(current.duplicateStrikes() == 0)
            filled = filled.withDuplicates(DUPLICATE_STRIKES, DUPLICATE_DELETE_THRESHOLD, DUPLICATE_STRIKE_THRESHOLD);
        if(current.copypastaStrikes() == 0)
            filled = filled.withCopypastaStrikes(COPYPASTA_STRIKES);
        filled = filled.withMaxMentions(current.maxMentions() == 0 ? MAX_MENTIONS : current.maxMentions(), 
                current.maxRoleMentions() == 0 ? MAX_ROLE_MENTIONS : current.maxRoleMentions());
        if(current.maxLines() == 0)
            filled = filled.withMaxLines(MAX_LINES);
        if(current.raidJoins() == 0)
            filled = filled.withAutoRaid(RAID_JOINS, RAID_SECONDS);
        if(current.dehoistCharacter().isEmpty())
            filled = filled.withDehoistCharacter(DEHOIST_CHARACTER);
        return filled;
    }
}
