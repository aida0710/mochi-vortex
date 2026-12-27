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
 * メッセージに付いていたファイル（添付ファイル、アバター、埋め込みの画像など）と、アーカイブの中での保存先。
 *
 * @param url  Discordでの場所。添付ファイルのURLは期限つきなので、あとからは開けない
 * @param path アーカイブの中のパス（media/… など）。保存していなければnull
 */
public record ArchivedFile(String url, String path)
{
    public boolean isSaved()
    {
        return path != null;
    }
}
