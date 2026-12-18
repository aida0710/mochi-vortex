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
package com.jagrosh.vortex.commands;

import com.jagrosh.vortex.Vortex;
import java.util.ArrayList;
import java.util.List;
import net.dv8tion.jda.api.interactions.DiscordLocale;
import net.dv8tion.jda.api.interactions.commands.Command;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandData;
import net.dv8tion.jda.api.interactions.commands.localization.LocalizationMap;
import org.junit.Test;
import static org.junit.Assert.*;

public class CommandSizeTest
{
    // Discordが受け付ける、1つのコマンドの名前・説明・選択肢の文字数の合計の上限
    private final static int MAX_COMMAND_CHARACTERS = 8000;
    
    @Test
    public void everyCommandFitsInDiscordsSizeLimit()
    {
        CommandDescriptions descriptions = new CommandDescriptions();
        for(SlashCommand command: Vortex.commands(null))
        {
            SlashCommandData data = command.data();
            descriptions.addJapanese(data);
            // 英語と日本語を足した数で比べる（言語ごとに数える場合より厳しい）
            int characters = data.getName().length() + described(data.getDescription(), data.getDescriptionLocalizations());
            List<OptionData> options = new ArrayList<>(data.getOptions());
            for(SubcommandData subcommand: data.getSubcommands())
            {
                characters += subcommand.getName().length() + described(subcommand.getDescription(), subcommand.getDescriptionLocalizations());
                options.addAll(subcommand.getOptions());
            }
            for(OptionData option: options)
            {
                characters += option.getName().length() + described(option.getDescription(), option.getDescriptionLocalizations());
                for(Command.Choice choice: option.getChoices())
                    characters += described(choice.getName(), choice.getNameLocalizations()) + choice.getAsString().length();
            }
            assertTrue("/" + data.getName() + ": " + characters, characters <= MAX_COMMAND_CHARACTERS);
        }
    }
    
    private static int described(String english, LocalizationMap localizations)
    {
        String japanese = localizations.get(DiscordLocale.JAPANESE);
        return english.length() + (japanese == null ? 0 : japanese.length());
    }
}
