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

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * アーカイブのディレクトリを、1つのZIPファイルにまとめる。
 */
public class ArchiveZipper
{
    /**
     * @param archiveRoot ZIPにするディレクトリ。この中のファイルが、ZIPの一番上に入る
     */
    public static void zip(Path archiveRoot, Path zipFile) throws IOException
    {
        Files.createDirectories(zipFile.getParent());
        List<Path> files;
        try(Stream<Path> found = Files.walk(archiveRoot))
        {
            files = found.filter(Files::isRegularFile).sorted().toList();
        }
        try(OutputStream out = Files.newOutputStream(zipFile); ZipOutputStream zip = new ZipOutputStream(out))
        {
            for(Path file: files)
            {
                String name = archiveRoot.relativize(file).toString().replace('\\', '/');
                // 画像や動画は圧縮済みなので、圧縮に時間を使わない
                zip.setLevel(isText(name) ? Deflater.DEFAULT_COMPRESSION : Deflater.NO_COMPRESSION);
                zip.putNextEntry(new ZipEntry(name));
                Files.copy(file, zip);
                zip.closeEntry();
            }
        }
    }
    
    /**
     * @return ページ（HTML）、データ（JSON）、スタイルのように、圧縮で小さくなるファイルならtrue
     */
    private static boolean isText(String name)
    {
        return !name.contains("/") || name.startsWith(ChannelPageWriter.PAGES_DIRECTORY + "/") || name.startsWith(ChannelPageWriter.DATA_DIRECTORY + "/");
    }
}
