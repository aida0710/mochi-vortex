import { useGuildConfig } from '../../config/GuildConfigContext';
import { useI18n } from '../../i18n/I18nContext';
import { Card } from '../../ui/Card';
import { RoleCheckList } from '../../ui/RoleCheckList';
import { SettingRow } from '../../ui/SettingRow';
import { TextChannelOptions } from '../../ui/TextChannelOptions';
import { ForumDigestRow } from './ForumDigestRow';
import type { ForumSectionProps } from './ForumsPage';

/** 投稿に対応するロールと、その人たちへの通知先 */
export function ForumStaffCard(section: ForumSectionProps) {
  const { support, onChange } = section;
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const f = t.forums;
  const isNotifyChannelHidden = support.notifyChannelId !== null && !config.channels.some(({ id }) => id === support.notifyChannelId);
  const changeNotifyChannel = (notifyChannelId: string | null) => {
    // 一覧は通知先に送るので、通知先が無ければ一覧も送れない
    onChange({ ...support, notifyChannelId, digestHour: notifyChannelId === null ? null : support.digestHour });
  };
  return (
    <Card title={f.staffRoles} description={f.staffRolesHint}>
      <RoleCheckList roles={config.roles} selectedIds={support.staffRoleIds} onChange={(staffRoleIds) => onChange({ ...support, staffRoleIds })} />
      <div className="page-section">
        <SettingRow label={f.notifyChannel} hint={f.notifyChannelHint}>
          <select
            aria-label={f.notifyChannel}
            value={support.notifyChannelId ?? ''}
            onChange={(event) => changeNotifyChannel(event.target.value || null)}
          >
            <option value="">{f.noNotification}</option>
            {isNotifyChannelHidden && <option value={support.notifyChannelId!}>{t.common.hiddenChannel}</option>}
            <TextChannelOptions channels={config.channels} />
          </select>
        </SettingRow>
        <ForumDigestRow {...section} />
      </div>
    </Card>
  );
}
