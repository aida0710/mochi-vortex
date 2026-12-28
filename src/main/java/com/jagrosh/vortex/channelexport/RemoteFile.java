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

/**
 * アーカイブに保存したい、Discord上のファイル。
 *
 * @param directory     アーカイブの中の保存先のディレクトリ
 * @param fileName      保存するときの名前の元。使えない文字は置き換える
 * @param expectedBytes 分かっているファイルの大きさ。分からなければ UNKNOWN_SIZE
 */
public record RemoteFile(String url, String directory, String fileName, long expectedBytes)
{
    public final static long UNKNOWN_SIZE = -1;
    public final static String ATTACHMENT_DIRECTORY = "media";
    public final static String AVATAR_DIRECTORY = "avatars";
    
    /**
     * @return 大きさが分からず、名前をURLの末尾から決めるファイル（アバター、埋め込みの画像、スタンプ）
     */
    public static RemoteFile named(String url, String directory)
    {
        String path = url.split("[?#]", 2)[0];
        return new RemoteFile(url, directory, path.substring(path.lastIndexOf('/') + 1), UNKNOWN_SIZE);
    }
}
