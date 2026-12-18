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

import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;
import java.util.Set;
import com.jagrosh.vortex.Vortex;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.events.GenericEvent;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.session.ReadyEvent;
import net.dv8tion.jda.api.hooks.EventListener;
import net.dv8tion.jda.api.interactions.callbacks.IReplyCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * スラッシュコマンドをDiscordへ登録し、届いた実行とモーダルの送信を各コマンドへ渡す。
 */
public class CommandRegistry implements EventListener
{
    private final static Logger LOG = LoggerFactory.getLogger(CommandRegistry.class);
    
    private final Vortex vortex;
    private final CommandDescriptions descriptions = new CommandDescriptions();
    private final Map<String,SlashCommand> commandsByName = new LinkedHashMap<>();
    
    public CommandRegistry(Vortex vortex, List<SlashCommand> commands)
    {
        this.vortex = vortex;
        commands.forEach(command -> commandsByName.put(command.data().getName(), command));
    }

    @Override
    public void onEvent(GenericEvent event)
    {
        if(event instanceof ReadyEvent ready)
            registerCommands(ready);
        else if(event instanceof SlashCommandInteractionEvent interaction)
            onSlashCommand(interaction);
        else if(event instanceof ModalInteractionEvent modal)
            onModal(modal);
    }
    
    /**
     * コマンドの定義はBot全体で1つなので、最初のシャードが接続したときに1回だけ登録する。
     */
    private void registerCommands(ReadyEvent event)
    {
        if(event.getJDA().getShardInfo().getShardId() != 0)
            return;
        event.getJDA().updateCommands()
                .addCommands(commandsByName.values().stream().map(this::localizedData).collect(Collectors.toList()))
                .queue(registered -> LOG.info("Registered " + registered.size() + " slash commands"),
                        failure -> LOG.error("Failed to register slash commands", failure));
    }
    
    private SlashCommandData localizedData(SlashCommand command)
    {
        SlashCommandData data = command.data();
        Set<String> missing = descriptions.addJapanese(data);
        if(!missing.isEmpty())
            LOG.warn("No Japanese description for: " + missing);
        return data;
    }
    
    private void onSlashCommand(SlashCommandInteractionEvent event)
    {
        SlashCommand command = commandsByName.get(event.getName());
        if(command == null)
            return;
        run(event, "command /" + event.getName(), () -> command.isAllowed(event), () -> command.execute(event));
    }
    
    private void onModal(ModalInteractionEvent event)
    {
        String commandName = event.getModalId().split(ModalCommand.MODAL_ID_SEPARATOR, 2)[0];
        if(!(commandsByName.get(commandName) instanceof ModalCommand command))
            return;
        run(event, "modal " + event.getModalId(), () -> command.isAllowed(event), () -> command.onModal(event));
    }
    
    /**
     * サーバー内からで、使ってよい人のときだけ work を実行する。途中の例外はログに残し、エラーを応答する。
     *
     * @param name      ログに出す、実行したものの名前
     * @param isAllowed サーバー内からと確かめたあとで呼ぶ（実行した人をサーバーのメンバーとして調べるため）
     */
    private void run(IReplyCallback event, String name, BooleanSupplier isAllowed, Runnable work)
    {
        if(!event.isFromGuild())
        {
            event.reply(Replies.error(vortex.getMessageCatalog().text(vortex.getDefaultLanguage(), "command.notInDm"))).setEphemeral(true).queue();
            return;
        }
        if(!isAllowed.getAsBoolean())
        {
            event.reply(Replies.error(vortex.localizer(event.getGuild()).text("command.notAllowed"))).setEphemeral(true).queue();
            return;
        }
        try
        {
            work.run();
        }
        catch(RuntimeException ex)
        {
            LOG.error("Exception in " + name, ex);
            String message = Replies.error(vortex.localizer(event.getGuild()).text("command.unexpectedError"));
            if(event.isAcknowledged())
                event.getHook().sendMessage(message).queue();
            else
                event.reply(message).setEphemeral(true).queue();
        }
    }
}
