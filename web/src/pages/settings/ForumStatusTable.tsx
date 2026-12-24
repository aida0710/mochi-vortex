import { BUTTON_STYLES, type ButtonStyle, type ForumStatus } from '../../api/types';
import { useI18n } from '../../i18n/I18nContext';
import { Card } from '../../ui/Card';
import type { ForumSectionProps } from './ForumsPage';

/** ステータスとして使うタグと、そのボタンの設定 */
export function ForumStatusTable({ forum, support, onChange }: ForumSectionProps) {
  const { t } = useI18n();
  const f = t.forums;
  const setStatuses = (statuses: ForumStatus[]) => onChange({ ...support, statuses });
  const change = (changed: ForumStatus) => setStatuses(support.statuses.map((each) => (each.tagId === changed.tagId ? changed : each)));
  // 対応の流れで使っているタグを残すと保存できないので、一緒に外す
  const remove = ({ tagId }: ForumStatus) => {
    const withoutTag = (flowTagId: string | null) => (flowTagId === tagId ? null : flowTagId);
    onChange({
      ...support,
      statuses: support.statuses.filter((each) => each.tagId !== tagId),
      openedTagId: withoutTag(support.openedTagId),
      staffRepliedTagId: withoutTag(support.staffRepliedTagId),
      resolvedTagId: withoutTag(support.resolvedTagId),
    });
  };
  const unusedTags = forum.tags.filter(({ id }) => !support.statuses.some((status) => status.tagId === id));
  return (
    <Card title={f.statuses} description={f.statusesDescription}>
      <table className="edit-table status-table">
        <thead>
          <tr>
            <th>{f.tag}</th>
            <th>{f.buttonStyle}</th>
            <th>{f.requiresReason}</th>
            <th>{f.notifies}</th>
            <th>{f.closes}</th>
            <th />
          </tr>
        </thead>
        <tbody>
          {support.statuses.map((status) => {
            const name = forum.tags.find(({ id }) => id === status.tagId)!.name;
            return (
              <tr key={status.tagId}>
                <td className="status-name">
                  <span className={`discord-button ${status.buttonStyle}`}>{name}</span>
                </td>
                <td data-label={f.buttonStyle}>
                  <select aria-label={`${name} ${f.buttonStyle}`} value={status.buttonStyle} onChange={(event) => change({ ...status, buttonStyle: event.target.value as ButtonStyle })}>
                    {BUTTON_STYLES.map((style) => (
                      <option key={style} value={style}>
                        {f.buttonStyles[style]}
                      </option>
                    ))}
                  </select>
                </td>
                <td data-label={f.requiresReason}>
                  <input type="checkbox" aria-label={`${name} ${f.requiresReason}`} checked={status.requiresReason} onChange={(event) => change({ ...status, requiresReason: event.target.checked })} />
                </td>
                <td data-label={f.notifies}>
                  <input type="checkbox" aria-label={`${name} ${f.notifies}`} checked={status.notifies} onChange={(event) => change({ ...status, notifies: event.target.checked })} />
                </td>
                <td data-label={f.closes}>
                  <input type="checkbox" aria-label={`${name} ${f.closes}`} checked={status.closes} onChange={(event) => change({ ...status, closes: event.target.checked })} />
                </td>
                <td className="row-actions">
                  <button type="button" className="button danger quiet" onClick={() => remove(status)}>
                    {t.common.delete}
                  </button>
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
      {unusedTags.length > 0 && (
        <div className="card-actions">
          <select
            aria-label={f.addStatus}
            value=""
            onChange={(event) => setStatuses([...support.statuses, { tagId: event.target.value, buttonStyle: 'secondary', requiresReason: false, notifies: false, closes: false }])}
          >
            <option value="">{f.addStatus}</option>
            {unusedTags.map(({ id, name }) => (
              <option key={id} value={id}>
                {name}
              </option>
            ))}
          </select>
        </div>
      )}
    </Card>
  );
}
