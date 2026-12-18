import { saveGeneral } from '../../api/client';
import { useGuildConfig } from '../../config/GuildConfigContext';
import { useDraft } from '../../config/useDraft';
import { Card } from '../../ui/Card';
import { PageHeader } from '../../ui/PageHeader';
import { RoleCheckList } from '../../ui/RoleCheckList';
import { SaveBar } from '../../ui/SaveBar';
import { SettingRow } from '../../ui/SettingRow';
import { TextChannelOptions } from '../../ui/TextChannelOptions';
import { LANGUAGES, useI18n } from '../../i18n/I18nContext';

// サーバー側の上限（GuildConfigService.MAX_SELECTED）
const MAX_MODERATOR_ROLES = 10;

export function GeneralPage() {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const draft = useDraft(config.general, (general) => saveGeneral(config.guild.id, general));
  const { modLogChannelId } = draft.value;
  // 設定を変える人が閲覧できないチャンネルは、一覧に無い。「出力しない」と見誤らないよう、別の選択肢で示す
  const isModLogChannelHidden = modLogChannelId !== null && !config.channels.some((channel) => channel.id === modLogChannelId);

  const roleOptions = config.roles.map((role) => (
    <option key={role.id} value={role.id}>
      {role.name}
    </option>
  ));

  return (
    <>
      <PageHeader title={t.general.title} lead={t.general.lead} />
      <Card title={t.general.logs} description={t.general.otherLogsNote}>
        <SettingRow label={t.general.modLog} hint={t.general.modLogHint}>
          <select
            aria-label={t.general.modLog}
            value={modLogChannelId ?? ''}
            onChange={(event) => draft.setValue({ ...draft.value, modLogChannelId: event.target.value || null })}
          >
            <option value="">{t.general.noModLog}</option>
            {isModLogChannelHidden && <option value={modLogChannelId}>{t.common.hiddenChannel}</option>}
            <TextChannelOptions channels={config.channels} />
          </select>
        </SettingRow>
      </Card>
      <Card>
        <SettingRow label={t.general.mutedRole} hint={t.general.mutedRoleHint}>
          <select
            aria-label={t.general.mutedRole}
            value={draft.value.mutedRoleId ?? ''}
            onChange={(event) => draft.setValue({ ...draft.value, mutedRoleId: event.target.value || null })}
          >
            <option value="">
              {config.mutedRoleFallbackName ? t.general.mutedRoleFallback(config.mutedRoleFallbackName) : t.general.mutedRoleTimeout}
            </option>
            {roleOptions}
          </select>
        </SettingRow>
        <SettingRow label={t.general.timezone} hint={t.general.timezoneHint}>
          <input
            type="text"
            aria-label={t.general.timezone}
            value={draft.value.timezone}
            onChange={(event) => draft.setValue({ ...draft.value, timezone: event.target.value })}
          />
        </SettingRow>
        <SettingRow label={t.general.botLanguage} hint={t.general.botLanguageHint}>
          <select
            aria-label={t.general.botLanguage}
            value={draft.value.botLanguage}
            onChange={(event) => draft.setValue({ ...draft.value, botLanguage: event.target.value })}
          >
            {Object.entries(LANGUAGES).map(([code, catalog]) => (
              <option key={code} value={code}>
                {catalog.languageName}
              </option>
            ))}
          </select>
        </SettingRow>
      </Card>
      <Card title={t.general.moderatorRoles} description={t.general.moderatorRolesDescription(MAX_MODERATOR_ROLES)}>
        <RoleCheckList
          roles={config.roles}
          selectedIds={draft.value.moderatorRoleIds}
          max={MAX_MODERATOR_ROLES}
          onChange={(moderatorRoleIds) => draft.setValue({ ...draft.value, moderatorRoleIds })}
        />
      </Card>
      <SaveBar draft={draft} />
    </>
  );
}
