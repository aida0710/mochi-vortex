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
package com.jagrosh.vortex.database;

import com.jagrosh.vortex.database.managers.GuildSelectionManager.GuildSelection;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * ロールやチャンネルを1つしか選べなかったときの設定を、GUILD_SELECTIONS テーブルへ移す。
 * 移した後に元の列やテーブルを消すので、2回目以降の起動では何もしない。
 */
class SingleSelectionMigration
{
    private final static Logger LOG = LoggerFactory.getLogger(SingleSelectionMigration.class);
    
    private final Connection connection;
    
    SingleSelectionMigration(Connection connection)
    {
        this.connection = connection;
    }
    
    /**
     * @throws SQLException 移せなかったとき。設定が欠けたまま動かないよう、呼び出し側は起動を止める
     */
    void run() throws SQLException
    {
        moveColumn("GUILD_SETTINGS", "MOD_ROLE_ID", GuildSelection.MODERATOR_ROLES, "ALTER TABLE GUILD_SETTINGS DROP COLUMN MOD_ROLE_ID");
        moveColumn("PROTECTION", "HONEYPOT_CHANNEL_ID", GuildSelection.HONEYPOT_CHANNELS, "ALTER TABLE PROTECTION DROP COLUMN HONEYPOT_CHANNEL_ID");
        moveColumn("VERIFICATION_ROLES", "ROLE_ID", GuildSelection.VERIFICATION_ROLES, "DROP TABLE VERIFICATION_ROLES");
    }
    
    private void moveColumn(String table, String column, GuildSelection selection, String removal) throws SQLException
    {
        if(!columnExists(table, column))
            return;
        try(Statement statement = connection.createStatement())
        {
            // 前回の起動が、移した後・消す前に止まっていても失敗しないよう、MERGE を使う
            int moved = statement.executeUpdate("MERGE INTO GUILD_SELECTIONS (GUILD_ID, SELECTION_ID, ENTITY_ID) KEY (GUILD_ID, SELECTION_ID, ENTITY_ID) "
                    + "SELECT GUILD_ID, " + selection.id + ", " + column + " FROM " + table + " WHERE " + column + " <> 0");
            statement.execute(removal);
            LOG.info("Moved " + moved + " settings from " + table + "." + column + " to GUILD_SELECTIONS");
        }
    }
    
    private boolean columnExists(String table, String column) throws SQLException
    {
        try(ResultSet columns = connection.getMetaData().getColumns(null, null, table, column))
        {
            return columns.next();
        }
    }
}
