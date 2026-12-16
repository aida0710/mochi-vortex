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
package com.jagrosh.vortex;

import com.jagrosh.vortex.i18n.Localizer;
import com.jagrosh.vortex.web.WebConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;

/**
 * Botがサーバーに追加されたときに、お礼と、設定画面・ドキュメントへのリンクを送る。
 */
public class GuildWelcome
{
    // Webの設定画面を動かしていないBot（セルフホスト）では、ドキュメントもBotからは配信されないので、GitHubのものを案内する
    private final static String DOCS_ON_GITHUB = "https://github.com/aida0710/mochi-vortex/blob/master/docs/index.md";
    
    private final Vortex vortex;
    
    public GuildWelcome(Vortex vortex)
    {
        this.vortex = vortex;
    }
    
    public void send(Guild guild)
    {
        TextChannel channel = channelFor(guild);
        if(channel == null)
            return;
        Localizer t = vortex.localizer(guild);
        channel.sendMessage(t.text("welcome.message", guild.getSelfMember().getUser().getName()))
                .setComponents(ActionRow.of(linkButtons(t, vortex.getWebConfig(), guild.getId())))
                .queue(sent -> {}, failure -> {});
    }
    
    /**
     * @return 参加のお知らせなどが出る、サーバーのシステムチャンネル。使えなければ、Botが書き込める一番上のテキストチャンネル。どちらも無ければnull
     */
    private static TextChannel channelFor(Guild guild)
    {
        return Stream.concat(Stream.of(guild).map(Guild::getSystemChannel), guild.getTextChannels().stream())
                .filter(Objects::nonNull)
                .filter(TextChannel::canTalk)
                .findFirst().orElse(null);
    }
    
    static List<Button> linkButtons(Localizer t, WebConfig web, String guildId)
    {
        List<Button> buttons = new ArrayList<>();
        if(web.enabled())
            buttons.add(Button.link(web.publicUrl() + "/guilds/" + guildId, t.text("welcome.settingsButton")));
        buttons.add(Button.link(web.enabled() ? web.publicUrl() + "/docs/" : DOCS_ON_GITHUB, t.text("welcome.docsButton")));
        return buttons;
    }
}
