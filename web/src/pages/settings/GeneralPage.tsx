import { saveGeneral } from '../../api/client';
import { useGuildConfig } from '../../config/GuildConfigContext';
import { useDraft } from '../../config/useDraft';
import { Card } from '../../ui/Card';
import { PageHeader } from '../../ui/PageHeader';
import { SaveBar } from '../../ui/SaveBar';
import { SettingRow } from '../../ui/SettingRow';
import { LANGUAGES, useI18n } from '../../i18n/I18nContext';

export function GeneralPage() {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const draft = useDraft(config.general, (general) => saveGeneral(config.guild.id, general));

  const roleOptions = config.roles.map((role) => (
    <option key={role.id} value={role.id}>
      {role.name}
    </option>
  ));

  return (
    <>
      <PageHeader title={t.general.title} lead={t.general.lead} />
      <Card>
        <SettingRow label={t.general.moderatorRole} hint={t.general.moderatorRoleHint}>
          <select
            aria-label={t.general.moderatorRole}
            value={draft.value.moderatorRoleId ?? ''}
            onChange={(event) => draft.setValue({ ...draft.value, moderatorRoleId: event.target.value || null })}
          >
            <option value="">{t.general.moderatorRoleNotSet}</option>
            {roleOptions}
          </select>
        </SettingRow>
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
      <SaveBar draft={draft} />
    </>
  );
}
