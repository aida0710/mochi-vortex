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
package com.jagrosh.vortex.web;

import com.jagrosh.vortex.config.InvalidSettingException;

/**
 * Webの設定画面と文字列で受け渡す、ロールやチャンネルなどのIDの変換。
 */
class EntityIds
{
    /**
     * @param unset 選ばれていないことを表す値
     */
    static String format(long id, long unset)
    {
        return id == unset ? null : Long.toUnsignedString(id);
    }
    
    static long parse(String id, long unset)
    {
        return id == null || id.isEmpty() ? unset : require(id);
    }
    
    static long require(String id)
    {
        try
        {
            return Long.parseUnsignedLong(id);
        }
        catch(NumberFormatException notAnId)
        {
            throw new InvalidSettingException("entityMissing");
        }
    }
}
