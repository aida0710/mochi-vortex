import type { ForumOption, ForumStatus } from '../../api/types';
import { useI18n } from '../../i18n/I18nContext';

type ForumStatusSelectProps = {
  label: string;
  forum: ForumOption;
  statuses: ForumStatus[];
  tagId: string | null;
  onChange: (tagId: string | null) => void;
};

/** ステータスとして登録したタグから1つを選ぶ欄 */
export function ForumStatusSelect({ label, forum, statuses, tagId, onChange }: ForumStatusSelectProps) {
  const { t } = useI18n();
  return (
    <select className="status-select" aria-label={label} value={tagId ?? ''} onChange={(event) => onChange(event.target.value || null)}>
      <option value="">{t.forums.unchanged}</option>
      {forum.tags
        .filter(({ id }) => statuses.some((status) => status.tagId === id))
        .map(({ id, name }) => (
          <option key={id} value={id}>
            {name}
          </option>
        ))}
    </select>
  );
}
