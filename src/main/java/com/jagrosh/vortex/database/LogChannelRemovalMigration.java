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

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * メッセージ・サーバー・ボイス・アバターのログの出力先の列を消す。これらのログはカスタムメッセージで送る。
 * 設定されていた出力先は移さない。消した後の起動では何もしない。
 */
class LogChannelRemovalMigration
{
    private final Connection connection;

    LogChannelRemovalMigration(Connection connection)
    {
        this.connection = connection;
    }

    /**
     * @throws SQLException 消せなかったとき。呼び出し側は起動を止める
     */
    void run() throws SQLException
    {
        try(Statement statement = connection.createStatement())
        {
            statement.execute("ALTER TABLE GUILD_SETTINGS DROP COLUMN IF EXISTS SERVERLOG_ID, MESSAGELOG_ID, VOICELOG_ID, AVATARLOG_ID");
        }
    }
}
