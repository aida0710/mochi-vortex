import type { ForumOption, ForumQuestion, ForumStatus } from '../../api/types';
import { useI18n } from '../../i18n/I18nContext';

type ForumAnswerTagsProps = {
  forum: ForumOption;
  statuses: ForumStatus[];
  options: ForumQuestion['options'];
  tagIds: ForumQuestion['tagIds'];
  onChange: (tagIds: ForumQuestion['tagIds']) => void;
};

/** 選択肢ごとに、回答に選ばれたときに投稿に付けるタグを選ぶ欄 */
export function ForumAnswerTags({ forum, statuses, options, tagIds, onChange }: ForumAnswerTagsProps) {
  const { t } = useI18n();
  // 入力中の選択肢には、前後の空白や空行が入っていることがある
  const enteredOptions = [...new Set(options.map((option) => option.trim()).filter(Boolean))];
  if (enteredOptions.length === 0) return null;

  // ステータスのタグは付けられない。あとからステータスに追加されたタグは、選び直せるように出しておく
  const selectableTags = (selectedId?: string) => forum.tags.filter(({ id }) => id === selectedId || !statuses.some(({ tagId }) => tagId === id));
  const setTag = (option: string, tagId: string) => {
    const others = Object.fromEntries(Object.entries(tagIds).filter(([each]) => each !== option));
    onChange(tagId ? { ...others, [option]: tagId } : others);
  };
  return (
    <details className="answer-tags">
      <summary>{t.forums.answerTags}</summary>
      <ul>
        {enteredOptions.map((option) => (
          <li key={option}>
            <label>
              <span>{option}</span>
              <select aria-label={option} value={tagIds[option] ?? ''} onChange={(event) => setTag(option, event.target.value)}>
                <option value="">{t.forums.noAnswerTag}</option>
                {selectableTags(tagIds[option]).map(({ id, name }) => (
                  <option key={id} value={id}>
                    {name}
                  </option>
                ))}
              </select>
            </label>
          </li>
        ))}
      </ul>
    </details>
  );
}
