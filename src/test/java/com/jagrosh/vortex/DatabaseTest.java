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
package com.jagrosh.vortex;

import com.jagrosh.vortex.automod.NewMemberRestriction;
import com.jagrosh.vortex.automod.SpamRule;
import com.jagrosh.vortex.config.SpamRuleSetting;
import com.jagrosh.vortex.database.Database;
import com.jagrosh.vortex.database.managers.GuildSelectionManager.GuildSelection;
import com.jagrosh.vortex.database.managers.GuildToggleManager.GuildToggle;
import com.jagrosh.vortex.database.managers.ProtectionManager.ProtectionSettings;
import java.lang.reflect.Proxy;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.dv8tion.jda.api.entities.Guild;
import org.junit.Test;
import static org.junit.Assert.*;

public class DatabaseTest
{
    /** カスタムメッセージに置き換えて消した、ログの出力先の列 */
    private final static List<String> OLD_LOG_CHANNEL_COLUMNS = List.of("SERVERLOG_ID", "MESSAGELOG_ID", "VOICELOG_ID", "AVATARLOG_ID");
    
    @Test
    public void allTablesAreCreatedOnEmptyDatabase() throws Exception
    {
        Database database = new Database("mem:vortex-test", "sa", "");
        assertFalse(database.getConnection().isClosed());
        database.shutdown();
    }
    
    @Test
    public void spamRulesAreSavedChangedAndRemoved() throws Exception
    {
        Database database = new Database("mem:vortex-spam-rules", "sa", "");
        Guild guild = guildWithId(1234L);
        assertTrue(database.spamRules.getRules(guild).isEmpty());
        
        database.spamRules.setRule(guild, SpamRule.EMOJIS, new SpamRuleSetting(10, 2));
        database.spamRules.setRule(guild, SpamRule.LINKS, new SpamRuleSetting(0, 1));
        assertEquals(new SpamRuleSetting(10, 2), database.spamRules.getRules(guild).get(SpamRule.EMOJIS));
        assertEquals(2, database.spamRules.getRules(guild).size());
        
        database.spamRules.setRule(guild, SpamRule.EMOJIS, new SpamRuleSetting(20, 3));
        assertEquals(new SpamRuleSetting(20, 3), database.spamRules.getRules(guild).get(SpamRule.EMOJIS));
        
        database.spamRules.setRule(guild, SpamRule.EMOJIS, SpamRuleSetting.DISABLED);
        assertFalse(database.spamRules.getRules(guild).containsKey(SpamRule.EMOJIS));
        assertTrue(database.spamRules.getRules(guildWithId(5678L)).isEmpty());
        database.shutdown();
    }
    
    @Test
    public void protectionSettingsKeepTheValuesOfOtherFeatures() throws Exception
    {
        Database database = new Database("mem:vortex-protection", "sa", "");
        Guild guild = guildWithId(1234L);
        assertFalse(database.protection.getSettings(guild).hasJoinGate());
        
        database.protection.setJoinGate(guild, 24, true);
        database.protection.setHoneypotStrikes(guild, 3);
        database.protection.setNukeAlertActions(guild, 10);
        assertEquals(new ProtectionSettings(24, true, 3, 10), database.protection.getSettings(guild));
        
        database.protection.setHoneypotStrikes(guild, 0);
        assertEquals(new ProtectionSettings(24, true, 0, 10), database.protection.getSettings(guild));
        database.shutdown();
    }
    
    @Test
    public void selectionsOfOneKindAreReplacedWithoutTouchingOthers() throws Exception
    {
        Database database = new Database("mem:vortex-selections", "sa", "");
        Guild guild = guildWithId(1234L);
        database.selections.replace(guild, GuildSelection.MODERATOR_ROLES, List.of(1L, 2L, 2L));
        database.selections.replace(guild, GuildSelection.HONEYPOT_CHANNELS, List.of(1L));
        assertEquals(Set.of(1L, 2L), database.selections.getIds(guild, GuildSelection.MODERATOR_ROLES));
        
        database.selections.replace(guild, GuildSelection.MODERATOR_ROLES, List.of(2L, 3L));
        assertEquals(Set.of(2L, 3L), database.selections.getIds(guild, GuildSelection.MODERATOR_ROLES));
        assertEquals(Set.of(1L), database.selections.getIds(guild, GuildSelection.HONEYPOT_CHANNELS));
        assertEquals(Set.of(), database.selections.getIds(guildWithId(5678L), GuildSelection.MODERATOR_ROLES));
        database.shutdown();
    }
    
    @Test
    public void singleSelectionsOfAnOlderDatabaseAreMovedOnce() throws Exception
    {
        // 閉じても消えないメモリ上のデータベースで、起動し直したときの動きを見る
        String url = "mem:vortex-migration;DB_CLOSE_DELAY=-1";
        Database fresh = new Database(url, "sa", "");
        try(Statement statement = fresh.getConnection().createStatement())
        {
            statement.execute("ALTER TABLE GUILD_SETTINGS ADD MOD_ROLE_ID BIGINT DEFAULT 0 NOT NULL");
            statement.execute("ALTER TABLE PROTECTION ADD HONEYPOT_CHANNEL_ID BIGINT DEFAULT 0 NOT NULL");
            statement.execute("CREATE TABLE VERIFICATION_ROLES(GUILD_ID BIGINT PRIMARY KEY, ROLE_ID BIGINT)");
            statement.execute("INSERT INTO GUILD_SETTINGS (GUILD_ID, MUTE_ROLE_ID, MOD_ROLE_ID) VALUES (1234, 55, 11), (5678, 66, 0)");
            statement.execute("INSERT INTO PROTECTION (GUILD_ID, HONEYPOT_CHANNEL_ID, HONEYPOT_STRIKES) VALUES (1234, 22, 3)");
            statement.execute("INSERT INTO VERIFICATION_ROLES VALUES (1234, 33)");
        }
        fresh.shutdown();
        
        Guild guild = guildWithId(1234L);
        for(int start = 0; start < 2; start++)
        {
            Database database = new Database(url, "sa", "");
            assertEquals(Set.of(11L), database.selections.getIds(guild, GuildSelection.MODERATOR_ROLES));
            assertEquals(Set.of(22L), database.selections.getIds(guild, GuildSelection.HONEYPOT_CHANNELS));
            assertEquals(Set.of(33L), database.selections.getIds(guild, GuildSelection.VERIFICATION_ROLES));
            assertEquals(Set.of(), database.selections.getIds(guildWithId(5678L), GuildSelection.MODERATOR_ROLES));
            assertEquals(3, database.protection.getSettings(guild).honeypotStrikes());
            assertEquals(55L, database.settings.getSettingsJson(guild).getLong("muteRole"));
            database.shutdown();
        }
    }
    
    @Test
    public void logChannelsOtherThanTheModLogAreRemovedFromAnOlderDatabase() throws Exception
    {
        String url = "mem:vortex-log-channel-removal;DB_CLOSE_DELAY=-1";
        Database fresh = new Database(url, "sa", "");
        try(Statement statement = fresh.getConnection().createStatement())
        {
            for(String column: OLD_LOG_CHANNEL_COLUMNS)
                statement.execute("ALTER TABLE GUILD_SETTINGS ADD " + column + " BIGINT DEFAULT 0 NOT NULL");
            statement.execute("INSERT INTO GUILD_SETTINGS (GUILD_ID, MODLOG_ID, SERVERLOG_ID, MESSAGELOG_ID, VOICELOG_ID, AVATARLOG_ID) "
                    + "VALUES (1234, 11, 12, 13, 14, 15)");
        }
        fresh.shutdown();
        
        for(int start = 0; start < 2; start++)
        {
            Database database = new Database(url, "sa", "");
            for(String column: OLD_LOG_CHANNEL_COLUMNS)
                try(ResultSet columns = database.getConnection().getMetaData().getColumns(null, null, "GUILD_SETTINGS", column))
                {
                    assertFalse(column + " is left", columns.next());
                }
            assertEquals(11L, database.settings.getSettingsJson(guildWithId(1234L)).getLong("modlog"));
            database.shutdown();
        }
    }
    
    @Test
    public void newMemberRestrictionsAreReplacedAndZeroTurnsThemOff() throws Exception
    {
        Database database = new Database("mem:vortex-new-members", "sa", "");
        Guild guild = guildWithId(1234L);
        assertTrue(database.newMemberRestrictions.getMinutes(guild).isEmpty());
        database.newMemberRestrictions.replace(guild, Map.of(NewMemberRestriction.LINKS, 1440, NewMemberRestriction.MESSAGES, 0));
        assertEquals(Map.of(NewMemberRestriction.LINKS, 1440), database.newMemberRestrictions.getMinutes(guild));
        database.newMemberRestrictions.replace(guild, Map.of(NewMemberRestriction.MENTIONS, 10));
        assertEquals(Map.of(NewMemberRestriction.MENTIONS, 10), database.newMemberRestrictions.getMinutes(guild));
        database.shutdown();
    }
    
    @Test
    public void togglesAreOffUntilEnabledAndCanBeTurnedOffAgain() throws Exception
    {
        Database database = new Database("mem:vortex-toggles", "sa", "");
        Guild guild = guildWithId(1234L);
        assertFalse(database.toggles.isEnabled(guild, GuildToggle.BOT_GATE));
        
        database.toggles.setEnabled(guild, GuildToggle.BOT_GATE, true);
        database.toggles.setEnabled(guild, GuildToggle.BOT_GATE, true);
        assertTrue(database.toggles.isEnabled(guild, GuildToggle.BOT_GATE));
        assertFalse(database.toggles.isEnabled(guild, GuildToggle.NUKE_QUARANTINE));
        
        database.toggles.setEnabled(guild, GuildToggle.BOT_GATE, false);
        assertFalse(database.toggles.isEnabled(guild, GuildToggle.BOT_GATE));
        database.shutdown();
    }
    
    @Test
    public void verificationRecordsFindOtherUsersAndExpire() throws Exception
    {
        Database database = new Database("mem:vortex-verifications", "sa", "");
        String address = "a".repeat(64), device = "b".repeat(64), otherDevice = "c".repeat(64);
        database.verificationRecords.save(1L, 100L, address, device, 1000L);
        database.verificationRecords.save(1L, 200L, address, otherDevice, 2000L);
        database.verificationRecords.save(1L, 300L, null, otherDevice, 3000L);
        
        assertEquals(List.of(200L), database.verificationRecords.otherUsersWithAddress(1L, 100L, address));
        assertEquals(List.of(), database.verificationRecords.otherUsersWithDevice(1L, 100L, device));
        assertEquals(List.of(300L), database.verificationRecords.otherUsersWithDevice(1L, 200L, otherDevice));
        // 別のサーバーの記録、アドレスを記録しなかった人、形のおかしいハッシュとは一致しない
        assertEquals(List.of(), database.verificationRecords.otherUsersWithAddress(2L, 100L, address));
        assertEquals(List.of(), database.verificationRecords.otherUsersWithAddress(1L, 100L, null));
        assertEquals(List.of(), database.verificationRecords.otherUsersWithAddress(1L, 100L, "' OR '1'='1"));
        
        database.verificationRecords.deleteOlderThan(2500L);
        assertEquals(List.of(), database.verificationRecords.otherUsersWithAddress(1L, 100L, address));
        assertEquals(List.of(300L), database.verificationRecords.otherUsersWithDevice(1L, 999L, otherDevice));
        database.shutdown();
    }
    
    /**
     * @return IDだけを答えるサーバー（データベースの読み書きは、サーバーのIDしか使わない）
     */
    private static Guild guildWithId(long id)
    {
        return (Guild) Proxy.newProxyInstance(Guild.class.getClassLoader(), new Class<?>[]{Guild.class}, (proxy, method, args) -> 
        {
            if(method.getName().equals("getIdLong"))
                return id;
            if(method.getName().equals("getId"))
                return Long.toString(id);
            throw new UnsupportedOperationException(method.getName());
        });
    }
}
