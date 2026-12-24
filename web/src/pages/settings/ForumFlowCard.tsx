import { useI18n } from '../../i18n/I18nContext';
import { Card } from '../../ui/Card';
import { NumberField } from '../../ui/NumberField';
import { Switch } from '../../ui/Switch';
import { ForumStatusSelect } from './ForumStatusSelect';
import type { ForumSectionProps } from './ForumsPage';

// 投稿の自動アーカイブの標準（3日）と合わせる
const INITIAL_INACTIVE_DAYS = 3;
// サーバー側の上限（ForumFlow.MAX_INACTIVE_DAYS）と同じ
const MAX_INACTIVE_DAYS = 30;

/** 投稿されてから解決するまでに、ステータスを自動で変える場面を、起きる順に並べる */
export function ForumFlowCard({ forum, support, onChange }: ForumSectionProps) {
  const f = useI18n().t.forums;
  const select = { forum, statuses: support.statuses };
  const tagName = (tagId: string | null) => forum.tags.find(({ id }) => id === tagId)?.name ?? f.unchanged;
  return (
    <Card title={f.flow} description={f.flowDescription}>
      <ol className="flow">
        <li>
          <div className="flow-head">
            <span className="setting-label">{f.flowOpened}</span>
            <ForumStatusSelect {...select} label={f.flowOpened} tagId={support.openedTagId} onChange={(openedTagId) => onChange({ ...support, openedTagId })} />
          </div>
          <div className="setting-hint">{f.flowOpenedHint}</div>
        </li>
        <li>
          <div className="flow-head">
            <span className="setting-label">{f.flowReplied}</span>
            <ForumStatusSelect
              {...select}
              label={f.flowReplied}
              tagId={support.staffRepliedTagId}
              onChange={(staffRepliedTagId) => onChange({ ...support, staffRepliedTagId })}
            />
          </div>
          <div className="setting-hint">{f.flowRepliedHint}</div>
        </li>
        <li>
          <div className="flow-head">
            <span className="setting-label">{f.flowResolved}</span>
            <ForumStatusSelect {...select} label={f.flowResolved} tagId={support.resolvedTagId} onChange={(resolvedTagId) => onChange({ ...support, resolvedTagId })} />
          </div>
          <div className="setting-hint">{f.flowResolvedHint}</div>
        </li>
        <li>
          <div className="flow-head">
            <span className="setting-label">{f.flowInactive}</span>
            {support.inactiveDays > 0 && (
              <NumberField
                label={f.flowInactive}
                suffix={f.days}
                value={support.inactiveDays}
                min={1}
                max={MAX_INACTIVE_DAYS}
                onChange={(inactiveDays) => onChange({ ...support, inactiveDays })}
              />
            )}
            <Switch
              label={f.flowInactive}
              checked={support.inactiveDays > 0}
              onChange={(isOn) => onChange({ ...support, inactiveDays: isOn ? INITIAL_INACTIVE_DAYS : 0 })}
            />
          </div>
          <div className="setting-hint">{f.flowInactiveHint(tagName(support.staffRepliedTagId))}</div>
          {support.inactiveDays > 0 && (
            <dl className="flow-branches">
              <dt>{f.flowInactiveStaff}</dt>
              <dd>
                <span className="badge">{tagName(support.resolvedTagId)}</span>
              </dd>
              <dt>{f.flowInactiveOther}</dt>
              <dd>
                {f.flowAsk} → {f.flowAskAgain(support.inactiveDays)} <span className="badge">{tagName(support.resolvedTagId)}</span>
              </dd>
            </dl>
          )}
        </li>
        <li>
          <div className="flow-head">
            <span className="setting-label">{f.flowReopened}</span>
            {support.reopens && <span className="badge">{tagName(support.staffRepliedTagId)}</span>}
            <Switch label={f.flowReopened} checked={support.reopens} onChange={(reopens) => onChange({ ...support, reopens })} />
          </div>
        </li>
      </ol>
    </Card>
  );
}
