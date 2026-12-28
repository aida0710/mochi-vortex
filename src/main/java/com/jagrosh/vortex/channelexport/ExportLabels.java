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

import com.jagrosh.vortex.i18n.Localizer;

/**
 * アーカイブのHTMLに書く、見出しや注記の文。エクスポートしたサーバーの言語で書く。
 */
public class ExportLabels
{
    private final Localizer t;
    
    public ExportLabels(Localizer t)
    {
        this.t = t;
    }
    
    public String languageCode()
    {
        return t.language().code;
    }
    
    public String index()
    {
        return t.text("channelexport.html.index");
    }
    
    public String indexTitle(String channelName)
    {
        return t.text("channelexport.html.indexTitle", channelName);
    }
    
    public String server()
    {
        return t.text("channelexport.html.server");
    }
    
    public String exportedAt()
    {
        return t.text("channelexport.html.exportedAt");
    }
    
    public String exportedBy()
    {
        return t.text("channelexport.html.exportedBy");
    }
    
    public String channel()
    {
        return t.text("channelexport.html.channel");
    }
    
    public String messages()
    {
        return t.text("channelexport.html.messages");
    }
    
    public String unsavedFiles(int count)
    {
        return t.text("channelexport.html.unsavedFiles", count);
    }
    
    public String noMessages()
    {
        return t.text("channelexport.html.noMessages");
    }
    
    public String previousPage()
    {
        return t.text("channelexport.html.previousPage");
    }
    
    public String nextPage()
    {
        return t.text("channelexport.html.nextPage");
    }
    
    public String page(int number)
    {
        return t.text("channelexport.html.page", number);
    }
    
    public String bot()
    {
        return t.text("channelexport.html.bot");
    }
    
    public String edited()
    {
        return t.text("channelexport.html.edited");
    }
    
    public String pinned()
    {
        return t.text("channelexport.html.pinned");
    }
    
    public String replyTo()
    {
        return t.text("channelexport.html.replyTo");
    }
    
    public String deletedMessage()
    {
        return t.text("channelexport.html.deletedMessage");
    }
    
    public String forwarded()
    {
        return t.text("channelexport.html.forwarded");
    }
    
    public String spoiler()
    {
        return t.text("channelexport.html.spoiler");
    }
    
    public String notSaved()
    {
        return t.text("channelexport.html.notSaved");
    }
    
    public String sticker()
    {
        return t.text("channelexport.html.sticker");
    }
    
    public String poll()
    {
        return t.text("channelexport.html.poll");
    }
    
    public String votes(int count)
    {
        return t.text("channelexport.html.votes", count);
    }
    
    /**
     * @param type メッセージの種類（MessageType の名前）
     * @return 参加やピン留めのような、本文を持たないメッセージの説明。通常のメッセージならnull
     */
    public String systemMessage(String type)
    {
        return switch(type)
        {
            case ExportedMessage.DEFAULT_TYPE, ExportedMessage.REPLY_TYPE, "SLASH_COMMAND", "CONTEXT_COMMAND" -> null;
            case "GUILD_MEMBER_JOIN" -> t.text("channelexport.html.system.join");
            case "CHANNEL_PINNED_ADD" -> t.text("channelexport.html.system.pin");
            case "THREAD_CREATED" -> t.text("channelexport.html.system.threadCreated");
            case ExportedMessage.THREAD_STARTER_TYPE -> t.text("channelexport.html.system.threadStarter");
            case "GUILD_MEMBER_BOOST", "GUILD_BOOST_TIER_1", "GUILD_BOOST_TIER_2", "GUILD_BOOST_TIER_3" -> t.text("channelexport.html.system.boost");
            default -> t.text("channelexport.html.system.other", type);
        };
    }
}
