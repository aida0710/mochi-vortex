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
package com.jagrosh.vortex.channelexport;

import com.jagrosh.vortex.channelexport.ChannelExport.Request;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

public class ChannelExportStoreTest
{
    private final static long GUILD_ID = 100L;
    private final static long OTHER_GUILD_ID = 101L;
    
    private Path directory;
    private ChannelExportStore store;
    
    @Before
    public void createStore() throws Exception
    {
        directory = Files.createTempDirectory("channel-export-store");
        store = new ChannelExportStore(directory);
    }
    
    private ChannelExport saveCompleted(long guildId, long createdEpochSeconds, long archiveBytes) throws Exception
    {
        ChannelExport export = ChannelExport.queued(store.newId(), new Request(guildId, 200L, "雑談", false, 10L, "もち"), createdEpochSeconds)
                .started(1).completed(archiveBytes, 0);
        store.save(export);
        Files.write(store.archiveOf(export), new byte[(int) archiveBytes]);
        return export;
    }
    
    @Test
    public void savedExportsAreListedNewestFirstForTheirServerOnly() throws Exception
    {
        ChannelExport older = saveCompleted(GUILD_ID, 1000L, 10);
        ChannelExport newer = saveCompleted(GUILD_ID, 2000L, 20);
        saveCompleted(OTHER_GUILD_ID, 3000L, 30);
        
        assertEquals(List.of(newer, older), store.list(GUILD_ID));
        assertEquals(60, store.storedBytes());
        assertEquals(older, store.find(GUILD_ID, older.id()).orElseThrow());
        assertTrue("an export of another server is not found", store.find(OTHER_GUILD_ID, older.id()).isEmpty());
    }
    
    @Test
    public void anIdThatIsNotAnExportIdIsNeverUsedAsAFileName() throws Exception
    {
        ChannelExport export = saveCompleted(GUILD_ID, 1000L, 10);
        // サーバーのディレクトリの外にある状態のファイルを指す名前
        Files.copy(directory.resolve("archives").resolve("100").resolve(export.id() + ".json"), directory.resolve("archives").resolve("outside.json"));
        
        assertTrue(store.find(GUILD_ID, "../outside").isEmpty());
        assertTrue(store.find(GUILD_ID, export.id().toUpperCase()).isEmpty());
        assertTrue(store.find(GUILD_ID, "").isEmpty());
    }
    
    @Test
    public void exportsOlderThanTheRetentionAreDeletedWithTheirFiles() throws Exception
    {
        ChannelExport expired = saveCompleted(GUILD_ID, 1000L, 10);
        ChannelExport kept = saveCompleted(GUILD_ID, 2000L, 20);
        
        store.deleteCreatedBefore(2000L);
        
        assertEquals(List.of(kept), store.list(GUILD_ID));
        assertFalse(Files.exists(store.archiveOf(expired)));
        assertTrue(Files.exists(store.archiveOf(kept)));
    }
}
