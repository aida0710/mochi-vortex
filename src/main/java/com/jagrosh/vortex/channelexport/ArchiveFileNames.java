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

import java.util.Locale;
import java.util.Set;

/**
 * アーカイブに保存するファイルの名前の決め方。
 */
public class ArchiveFileNames
{
    // 長い名前は、ZIPを展開する環境によっては扱えない
    private final static int MAX_NAME_LENGTH = 80;
    // ブラウザで開くとスクリプトが動く形式。アーカイブは手元のファイルとして開くので、テキストとして表示される名前に変える
    private final static Set<String> SCRIPTABLE_EXTENSIONS = Set.of("html", "htm", "xhtml", "xht", "shtml", "mhtml", "mht", "svg", "svgz", "xml", "js", "mjs", "hta");
    private final static String TEXT_SUFFIX = ".txt";
    private final static String FALLBACK_NAME = "file";
    
    /**
     * @return 英数字と . _ - だけの名前。ディレクトリの区切りや .. を含む名前を渡されても、1つのファイル名になる
     */
    public static String sanitize(String name)
    {
        String safe = name.replaceAll("[^A-Za-z0-9._-]", "_").replaceAll("^\\.+", "_");
        if(safe.length() > MAX_NAME_LENGTH)
            safe = safe.substring(safe.length() - MAX_NAME_LENGTH);
        if(safe.isEmpty())
            safe = FALLBACK_NAME;
        return SCRIPTABLE_EXTENSIONS.contains(extensionOf(safe)) ? safe + TEXT_SUFFIX : safe;
    }
    
    /**
     * @return 小文字の拡張子。無ければ空文字
     */
    public static String extensionOf(String name)
    {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
