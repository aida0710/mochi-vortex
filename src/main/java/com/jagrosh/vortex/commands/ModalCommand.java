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

import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;

/**
 * 入力欄の画面（モーダル）を開き、送信された内容を受け取るコマンド。
 * モーダルのIDは「コマンド名:」で始める（届いた送信を、このコマンドへ振り分けるため）。
 */
public interface ModalCommand extends SlashCommand
{
    /** モーダルのIDで、コマンド名とそのあとを分ける文字 */
    String MODAL_ID_SEPARATOR = ":";
    
    /**
     * 送信された内容を処理する。3秒以内に応答すること。
     * 呼ばれるのはサーバー内からだけで、送信した人の権限は {@link #isAllowed(ModalInteractionEvent)} で確認済み。
     */
    void onModal(ModalInteractionEvent event);
    
    /**
     * @return 送信した人が、いまもこのコマンドを使ってよいならtrue。モーダルを開いてから送信するまでに、権限が変わることがある
     */
    boolean isAllowed(ModalInteractionEvent event);
}
