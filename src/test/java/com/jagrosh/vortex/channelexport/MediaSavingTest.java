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

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Test;
import static org.junit.Assert.*;

public class MediaSavingTest
{
    @Test
    public void onlyHttpsUrlsOfDiscordsCdnAreFetched()
    {
        assertNotNull(DiscordMediaSaver.discordCdnLocation("https://cdn.discordapp.com/attachments/1/2/a.png?ex=1&hm=2"));
        assertNotNull(DiscordMediaSaver.discordCdnLocation("https://media.discordapp.net/stickers/1.gif"));
        assertNotNull(DiscordMediaSaver.discordCdnLocation("https://images-ext-1.discordapp.net/external/abc/https/example.com/a.png"));
        
        assertNull(DiscordMediaSaver.discordCdnLocation("http://cdn.discordapp.com/attachments/1/2/a.png"));
        assertNull(DiscordMediaSaver.discordCdnLocation("https://example.com/a.png"));
        assertNull(DiscordMediaSaver.discordCdnLocation("https://cdn.discordapp.com.example.com/a.png"));
        assertNull(DiscordMediaSaver.discordCdnLocation("https://cdn.discordapp.com@example.com/a.png"));
        assertNull(DiscordMediaSaver.discordCdnLocation("https://cdn.discordapp.com:8443/a.png"));
        assertNull(DiscordMediaSaver.discordCdnLocation("https://127.0.0.1/a.png"));
        assertNull(DiscordMediaSaver.discordCdnLocation("file:///etc/passwd"));
        assertNull(DiscordMediaSaver.discordCdnLocation("not a url"));
    }
    
    @Test
    public void aFileThatIsNotOnDiscordsCdnOrDoesNotFitIsCountedAsUnsaved() throws Exception
    {
        Path archiveRoot = Files.createTempDirectory("channel-export-media");
        DiscordMediaSaver media = new DiscordMediaSaver(archiveRoot, new ArchiveBudget(1000));
        
        assertFalse(media.save(RemoteFile.named("https://example.com/a.png", RemoteFile.ATTACHMENT_DIRECTORY)).isSaved());
        // 大きさが残りの量を超えると分かっているファイルは、取得を始めない
        assertFalse(media.save(new RemoteFile("https://cdn.discordapp.com/attachments/1/2/big.zip", RemoteFile.ATTACHMENT_DIRECTORY, "big.zip", 1001)).isSaved());
        
        // 同じファイルは、何度出てきても1個と数える
        assertFalse(media.save(RemoteFile.named("https://example.com/a.png", RemoteFile.ATTACHMENT_DIRECTORY)).isSaved());
        assertEquals(2, media.unsavedCount());
        assertFalse(Files.exists(archiveRoot.resolve(RemoteFile.ATTACHMENT_DIRECTORY)));
    }
    
    @Test
    public void aSavedFileNameCannotLeaveItsDirectoryOrRunAsAPage()
    {
        String traversal = ArchiveFileNames.sanitize("../../etc/passwd");
        assertFalse(traversal, traversal.contains("/"));
        assertFalse(traversal, traversal.startsWith("."));
        assertEquals("_", ArchiveFileNames.sanitize(".."));
        assertEquals("page.html.txt", ArchiveFileNames.sanitize("page.html"));
        assertEquals("image.SVG.txt", ArchiveFileNames.sanitize("image.SVG"));
        assertEquals("archive.mht.txt", ArchiveFileNames.sanitize("archive.mht"));
        assertEquals("photo.png", ArchiveFileNames.sanitize("photo.png"));
        assertEquals("__.png", ArchiveFileNames.sanitize("写真.png"));
    }
}
