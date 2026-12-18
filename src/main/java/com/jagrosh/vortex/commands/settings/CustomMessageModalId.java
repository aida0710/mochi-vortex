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
package com.jagrosh.vortex.commands.settings;

import com.jagrosh.vortex.commands.ModalCommand;
import com.jagrosh.vortex.custommessage.CustomMessage;
import com.jagrosh.vortex.custommessage.CustomMessageEvent;
import java.util.Objects;

/**
 * カスタムメッセージの文面を入力するモーダルのID。Botはモーダルを開いたことを覚えていないので、
 * 送信されたときに、何をどこへ保存するかをIDから読み戻す。
 *
 * @param commandName  モーダルを開いたコマンドの名前（送信の振り分けに使う）
 * @param number       変更する登録の番号。追加なら {@link #NEW}
 * @param fingerprint  変更する前の登録の印。開いてから送信するまでに、その番号の登録が変わっていないかを確かめる。追加なら空
 * @param event        送るきっかけのイベント
 * @param channelId    送信先のチャンネル。本人へのDMなら CustomMessage.NO_CHANNEL
 */
record CustomMessageModalId(String commandName, int number, String fingerprint, CustomMessageEvent event, long channelId, boolean directMessage)
{
    final static int NEW = 0;
    
    static CustomMessageModalId forNew(String commandName, CustomMessage draft)
    {
        return new CustomMessageModalId(commandName, NEW, "", draft.event(), draft.channelId(), draft.directMessage());
    }
    
    /**
     * @param current 変更する前の登録
     * @param edited  送信先を変えたあとの登録（文面はモーダルで入力する）
     */
    static CustomMessageModalId forEdit(String commandName, int number, CustomMessage current, CustomMessage edited)
    {
        return new CustomMessageModalId(commandName, number, fingerprint(current), edited.event(), edited.channelId(), edited.directMessage());
    }
    
    /**
     * @return 登録の中身から作る短い印。Botを再起動しても同じ値になる（enum の hashCode を使わない）
     */
    static String fingerprint(CustomMessage message)
    {
        return Integer.toHexString(Objects.hash(message.event().key, message.channelId(), message.directMessage(), message.template().text()));
    }
    
    boolean isNew()
    {
        return number == NEW;
    }
    
    String encode()
    {
        return String.join(ModalCommand.MODAL_ID_SEPARATOR, commandName, String.valueOf(number), fingerprint, event.key, 
                Long.toUnsignedString(channelId), directMessage ? "1" : "0");
    }
    
    /**
     * @return 読み戻したID。このコマンドのモーダルの形でなければnull
     */
    static CustomMessageModalId decode(String modalId)
    {
        String[] parts = modalId.split(ModalCommand.MODAL_ID_SEPARATOR, -1);
        if(parts.length != 6)
            return null;
        CustomMessageEvent event = CustomMessageEvent.ofKey(parts[3]);
        try
        {
            return event == null ? null : new CustomMessageModalId(parts[0], Integer.parseInt(parts[1]), parts[2], event, 
                    Long.parseUnsignedLong(parts[4]), parts[5].equals("1"));
        }
        catch(NumberFormatException malformed)
        {
            return null;
        }
    }
}
