import { useGuildConfig } from '../../config/GuildConfigContext';
import { useI18n } from '../../i18n/I18nContext';
import { Card } from '../../ui/Card';
import { NotifyChannelSelect } from '../../ui/NotifyChannelSelect';
import { RoleCheckList } from '../../ui/RoleCheckList';
import { SettingRow } from '../../ui/SettingRow';
import type { ForumSectionProps } from './ForumsPage';

/** 投稿に対応するロールと、その人たちへの通知先 */
export function ForumStaffCard({ support, onChange }: ForumSectionProps) {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const f = t.forums;
  return (
    <Card title={f.staffRoles} description={f.staffRolesHint}>
      <RoleCheckList roles={config.roles} selectedIds={support.staffRoleIds} onChange={(staffRoleIds) => onChange({ ...support, staffRoleIds })} />
      <div className="page-section">
        <SettingRow label={f.notifyChannel} hint={f.notifyChannelHint}>
          <NotifyChannelSelect
            label={f.notifyChannel}
            channelId={support.notifyChannelId}
            onChange={(notifyChannelId) => onChange({ ...support, notifyChannelId })}
          />
        </SettingRow>
      </div>
    </Card>
  );
}
