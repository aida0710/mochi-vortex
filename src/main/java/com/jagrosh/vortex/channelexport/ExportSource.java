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

import java.util.List;
import java.util.function.Consumer;

/**
 * エクスポートするチャンネルと、そのメッセージの取得元。
 */
public interface ExportSource
{
    /**
     * @return エクスポートするチャンネル。指定されたチャンネルが先で、スレッドは作られた順
     */
    List<ExportedChannel> channels();
    
    /**
     * そのチャンネルのメッセージを、古い順に1件ずつ渡す。全部をメモリに持たないよう、取得しながら渡す。
     */
    void forEachMessage(ExportedChannel channel, Consumer<ExportedMessage> receiver);
}
