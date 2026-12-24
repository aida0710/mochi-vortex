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

import com.jagrosh.vortex.config.InvalidSettingException;
import com.jagrosh.vortex.forum.ForumQuestion;
import com.jagrosh.vortex.forum.ForumQuestionnaire;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import net.dv8tion.jda.api.entities.channel.concrete.ForumChannel;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;
import net.dv8tion.jda.api.interactions.commands.build.SubcommandData;

/**
 * /forum のサブコマンドのうち、投稿者への質問を設定するもの。
 */
final class ForumQuestionSubcommands
{
    final static String QUESTION = "question";
    final static String REMOVE_QUESTION = "removequestion";
    final static String CHOICE_TAG = "choicetag";
    final static String TITLE = "questiontitle";
    private final static String LABEL_OPTION = "question";
    private final static String CHOICES_OPTION = "choices";
    private final static String CHOICE_OPTION = "choice";
    private final static String TAG_OPTION = "tag";
    private final static String TITLE_OPTION = "title";
    private final static String CHOICE_SEPARATOR = ",";
    
    private ForumQuestionSubcommands() {}
    
    static SubcommandData[] data()
    {
        return new SubcommandData[] {
                new SubcommandData(QUESTION, "Adds a question for the poster, or changes its choices")
                        .addOptions(ForumCommand.forumOption(), labelOption("Question"),
                                new OptionData(OptionType.STRING, CHOICES_OPTION, "Choices separated by commas (omit to let the poster type the answer)", false)),
                new SubcommandData(REMOVE_QUESTION, "Removes a question for the poster")
                        .addOptions(ForumCommand.forumOption(), labelOption("Question to remove")),
                new SubcommandData(CHOICE_TAG, "Sets the tag that a post gets when a choice is the answer")
                        .addOptions(ForumCommand.forumOption(), labelOption("Question"),
                                new OptionData(OptionType.STRING, CHOICE_OPTION, "Choice", true).setMaxLength(ForumQuestion.MAX_OPTION_LENGTH),
                                ForumCommand.tagOption(TAG_OPTION, "Name of the tag (omit to stop adding a tag)", false)),
                new SubcommandData(TITLE, "Sets the title of the message with the questions")
                        .addOptions(ForumCommand.forumOption(), new OptionData(OptionType.STRING, TITLE_OPTION, "Title (omit to use the default title)", false)
                                .setMaxLength(ForumQuestionnaire.MAX_TITLE_LENGTH))};
    }
    
    private static OptionData labelOption(String description)
    {
        return new OptionData(OptionType.STRING, LABEL_OPTION, description, true).setMaxLength(ForumQuestion.MAX_LABEL_LENGTH);
    }
    
    static ForumQuestionnaire change(SlashCommandInteractionEvent event, ForumChannel forum, ForumQuestionnaire current)
    {
        return switch(event.getSubcommandName())
        {
            case QUESTION -> current.withQuestions(withQuestion(current.questions(), givenQuestion(event, current)));
            case REMOVE_QUESTION -> current.withQuestions(withoutQuestion(current.questions(), requireQuestion(event, current)));
            case CHOICE_TAG -> current.withQuestions(withQuestion(current.questions(), withChoiceTag(event, forum, requireQuestion(event, current))));
            case TITLE -> current.withTitle(event.getOption(TITLE_OPTION, "", OptionMapping::getAsString).trim());
            default -> throw new IllegalArgumentException("Unknown subcommand: " + event.getSubcommandName());
        };
    }
    
    /**
     * @return 指定された質問。登録済みの質問の選択肢を変えるときは、残っている選択肢のタグを引き継ぐ
     */
    private static ForumQuestion givenQuestion(SlashCommandInteractionEvent event, ForumQuestionnaire current)
    {
        String choices = event.getOption(CHOICES_OPTION, "", OptionMapping::getAsString);
        ForumQuestion given = ForumQuestion.ofInput(event.getOption(LABEL_OPTION, OptionMapping::getAsString), List.of(choices.split(CHOICE_SEPARATOR)));
        return findQuestion(current, given.label()).map(question -> given.withTags(question.tagIds())).orElse(given);
    }
    
    /**
     * @return 指定された選択肢に、指定されたタグを付ける設定にした質問。タグが省略されていれば、付けない設定にする
     */
    private static ForumQuestion withChoiceTag(SlashCommandInteractionEvent event, ForumChannel forum, ForumQuestion question)
    {
        String choice = event.getOption(CHOICE_OPTION, OptionMapping::getAsString).trim();
        if(!question.options().contains(choice))
            throw new InvalidSettingException("forumOptionUnknown", question.label(), choice);
        Map<String,Long> tagIds = new HashMap<>(question.tagIds());
        String tagName = event.getOption(TAG_OPTION, OptionMapping::getAsString);
        if(tagName == null)
            tagIds.remove(choice);
        else
            tagIds.put(choice, ForumCommand.requireTag(forum, tagName));
        return question.withTags(tagIds);
    }
    
    /**
     * @return 質問を追加した一覧。同じ質問があれば、並び順を変えずに置き換える
     */
    private static List<ForumQuestion> withQuestion(List<ForumQuestion> questions, ForumQuestion given)
    {
        List<ForumQuestion> changed = new ArrayList<>(questions);
        changed.replaceAll(question -> question.label().equals(given.label()) ? given : question);
        if(!changed.contains(given))
            changed.add(given);
        return changed;
    }
    
    private static List<ForumQuestion> withoutQuestion(List<ForumQuestion> questions, ForumQuestion removed)
    {
        return questions.stream().filter(question -> !question.equals(removed)).collect(Collectors.toList());
    }
    
    private static ForumQuestion requireQuestion(SlashCommandInteractionEvent event, ForumQuestionnaire current)
    {
        String label = event.getOption(LABEL_OPTION, OptionMapping::getAsString);
        return findQuestion(current, label.trim()).orElseThrow(() -> new InvalidSettingException("forumQuestionUnknown", label, 
                current.questions().stream().map(ForumQuestion::label).collect(Collectors.joining(" / "))));
    }
    
    private static Optional<ForumQuestion> findQuestion(ForumQuestionnaire questionnaire, String label)
    {
        return questionnaire.questions().stream().filter(question -> question.label().equals(label)).findFirst();
    }
}
