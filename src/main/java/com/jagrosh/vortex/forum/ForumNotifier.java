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
package com.jagrosh.vortex.forum;

import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.exceptions.PermissionException;
import net.dv8tion.jda.api.utils.messages.MessageCreateData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * フォーラムの通知先のチャンネルへの送信。
 */
class ForumNotifier
{
    private final static Logger LOG = LoggerFactory.getLogger(ForumNotifier.class);
    
    private ForumNotifier() {}
    
    /**
     * 通知先が無ければ、何もしない。
     */
    static void send(ManagedForum forum, MessageCreateData notification)
    {
        TextChannel channel = forum.guild().getTextChannelById(forum.support().notifications().channelId());
        if(channel == null)
            return;
        try
        {
            channel.sendMessage(notification).queue(sent -> {}, 
                    failure -> LOG.warn("Could not send a forum notification to {}: {}", channel.getId(), failure.getMessage()));
        }
        catch(PermissionException ignore) {} // 保存した後に、通知先の権限が外された
    }
}
