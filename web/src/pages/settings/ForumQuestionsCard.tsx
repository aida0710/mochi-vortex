import type { ForumQuestion } from '../../api/types';
import { useI18n } from '../../i18n/I18nContext';
import { Card } from '../../ui/Card';
import { ForumAnswerTags } from './ForumAnswerTags';
import type { ForumSectionProps } from './ForumsPage';

// サーバー側の上限（ForumQuestionnaire と ForumQuestion）と同じ
const MAX_TITLE_LENGTH = 45;
const MAX_QUESTIONS = 5;
const MAX_LABEL_LENGTH = 45;
const MIN_OPTION_ROWS = 3;

/** 新しい投稿で、投稿者に回答してもらう質問 */
export function ForumQuestionsCard({ forum, support, onChange }: ForumSectionProps) {
  const { t } = useI18n();
  const f = t.forums;
  const { questions } = support;
  const setQuestions = (changed: ForumQuestion[]) => onChange({ ...support, questions: changed });
  const change = (index: number, changed: Partial<ForumQuestion>) => setQuestions(questions.map((each, i) => (i === index ? { ...each, ...changed } : each)));
  return (
    <Card title={f.questions} description={f.questionsDescription}>
      {questions.length > 0 && (
        <>
          <label className="question-title">
            {f.questionnaireTitle}
            <input
              type="text"
              maxLength={MAX_TITLE_LENGTH}
              placeholder={f.defaultQuestionnaireTitle}
              value={support.questionnaireTitle}
              onChange={(event) => onChange({ ...support, questionnaireTitle: event.target.value })}
            />
          </label>
          <table className="edit-table question-table">
            <thead>
              <tr>
                <th>{f.question}</th>
                <th>{f.options}</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {questions.map(({ label, options, tagIds }, index) => (
                <tr key={index}>
                  <td data-label={f.question}>
                    <input
                      type="text"
                      aria-label={`${f.question} ${index + 1}`}
                      maxLength={MAX_LABEL_LENGTH}
                      placeholder={f.questionPlaceholder}
                      value={label}
                      onChange={(event) => change(index, { label: event.target.value })}
                    />
                  </td>
                  <td data-label={f.options}>
                    <textarea
                      aria-label={`${label} ${f.options}`}
                      rows={Math.max(MIN_OPTION_ROWS, options.length)}
                      placeholder={f.optionsPlaceholder}
                      value={options.join('\n')}
                      onChange={({ target }) => change(index, { options: target.value === '' ? [] : target.value.split('\n') })}
                    />
                    <ForumAnswerTags
                      forum={forum}
                      statuses={support.statuses}
                      options={options}
                      tagIds={tagIds}
                      onChange={(changed) => change(index, { tagIds: changed })}
                    />
                  </td>
                  <td className="row-actions">
                    <button type="button" className="button danger quiet" onClick={() => setQuestions(questions.filter((_, i) => i !== index))}>
                      {t.common.delete}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      )}
      <div className="card-actions">
        <button type="button" className="button" disabled={questions.length >= MAX_QUESTIONS} onClick={() => setQuestions([...questions, { label: '', options: [], tagIds: {} }])}>
          {f.addQuestion}
        </button>
      </div>
    </Card>
  );
}
