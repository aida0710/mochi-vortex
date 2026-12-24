/*
 * Copyright 2017 John Grosh (john.a.grosh@gmail.com).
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
package com.jagrosh.vortex.database;

import com.jagrosh.easysql.DatabaseConnector;
import com.jagrosh.vortex.database.managers.*;

/**
 *
 * @author John Grosh (john.a.grosh@gmail.com)
 */
public class Database extends DatabaseConnector
{
    public final AutomodManager automod; // automod settings
    public final NewMemberRestrictionManager newMemberRestrictions; // 参加から一定時間の制限
    public final GuildSelectionManager selections; // 複数選べるロールとチャンネル（モデレーターロールなど）
    public final GuildSettingsDataManager settings; // モデレーションログの出力先、ミュートロール、タイムゾーンなど
    public final IgnoreManager ignores; // ignored roles and channels
    public final AuditCacheManager auditcache; // cache of latest audit logs
    public final StrikeManager strikes; // strike counts for members
    public final PunishmentManager actions; // strike punishment settings
    public final TempMuteManager tempmutes;
    public final TempBanManager tempbans;
    public final TempSlowmodeManager tempslowmodes;
    public final InviteWhitelistManager inviteWhitelist;
    public final FilterManager filters;
    public final LockdownManager lockdowns; // ロックダウン中のチャンネル
    public final ProtectionManager protection; // 参加時の検査・ハニーポット・サーバー破壊の検知の設定
    public final GuildToggleManager toggles; // 有効・無効を切り替えるだけの機能
    public final VerificationRecordManager verificationRecords; // 認証の記録（サブアカウントの判定用）
    public final CustomMessageManager customMessages; // イベントごとに送るメッセージの登録
    public final ForumStatusManager forumStatuses; // フォーラムのステータスに使うタグ（forumSupports の一部）
    public final ForumQuestionManager forumQuestions; // 投稿者への質問（forumSupports の一部）
    public final ForumSupportManager forumSupports; // フォーラムの対応管理の設定
    public final ForumPostManager forumPosts; // 対応を管理しているフォーラムの投稿の状態
    public final LevelRewardManager levelRewards; // レベルに届いたメンバーに付けるロール（levels の一部）
    public final LevelSettingsManager levels; // レベルの設定
    public final MemberExpManager memberExp; // メンバーごとのEXP
    public final SpamRuleManager spamRules; // 追加の検査（絵文字の数など）の設定
    
    public Database(String host, String user, String pass) throws Exception
    {
        super(host, user, pass);
        
        automod = new AutomodManager(this);
        newMemberRestrictions = new NewMemberRestrictionManager(this);
        selections = new GuildSelectionManager(this);
        settings = new GuildSettingsDataManager(this, selections);
        ignores = new IgnoreManager(this);
        auditcache = new AuditCacheManager(this);
        strikes = new StrikeManager(this);
        actions = new PunishmentManager(this);
        tempmutes = new TempMuteManager(this);
        tempbans = new TempBanManager(this);
        tempslowmodes = new TempSlowmodeManager(this);
        inviteWhitelist = new InviteWhitelistManager(this);
        filters = new FilterManager(this);
        spamRules = new SpamRuleManager(this);
        customMessages = new CustomMessageManager(this);
        forumStatuses = new ForumStatusManager(this);
        forumQuestions = new ForumQuestionManager(this);
        forumSupports = new ForumSupportManager(this, forumStatuses, forumQuestions);
        forumPosts = new ForumPostManager(this);
        levelRewards = new LevelRewardManager(this);
        levels = new LevelSettingsManager(this, levelRewards, selections);
        memberExp = new MemberExpManager(this);
        lockdowns = new LockdownManager(this);
        protection = new ProtectionManager(this, selections);
        toggles = new GuildToggleManager(this);
        verificationRecords = new VerificationRecordManager(this);
        
        init();
        new SingleSelectionMigration(getConnection()).run();
        new LogChannelRemovalMigration(getConnection()).run();
    }
}
