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

import java.util.Map;
import net.dv8tion.jda.api.entities.Member;

/**
 * 投稿者が送信した、質問への回答。
 *
 * @param messageId 質問のメッセージのID
 * @param answers   質問の文から回答への対応。未回答の質問は入っていない
 */
public record SubmittedAnswers(Member poster, long messageId, Map<String,String> answers) {}
