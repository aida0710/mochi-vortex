import { saveNewMemberRestrictions } from '../../api/client';
import { NEW_MEMBER_RESTRICTIONS, type NewMemberRestrictionName } from '../../api/types';
import { useGuildConfig } from '../../config/GuildConfigContext';
import { useDraft } from '../../config/useDraft';
import { Card } from '../../ui/Card';
import { DurationInput } from '../../ui/DurationInput';
import { PageHeader } from '../../ui/PageHeader';
import { SaveBar } from '../../ui/SaveBar';
import { SettingRow } from '../../ui/SettingRow';
import { useI18n } from '../../i18n/I18nContext';

/** スイッチをオンにしたときに入れる時間（分）。発言の禁止は参加直後の案内を読む間だけ、ほかは荒らしが多い初日を目安にする */
const INITIAL_MINUTES: Record<NewMemberRestrictionName, number> = { messages: 10, links: 1440, attachments: 1440, mentions: 1440 };

export function NewMembersPage() {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const n = t.newMembers;
  const draft = useDraft(config.newMemberRestrictions, (restrictions) => saveNewMemberRestrictions(config.guild.id, restrictions));
  const change = (name: NewMemberRestrictionName, minutes: number) => draft.setValue({ ...draft.value, [name]: minutes });

  return (
    <>
      <PageHeader title={n.title} lead={n.lead} />
      <Card description={n.description}>
        {NEW_MEMBER_RESTRICTIONS.map((name) => {
          const minutes = draft.value[name];
          return (
            <SettingRow
              key={name}
              label={n.restrictions[name].name}
              hint={n.restrictions[name].hint}
              toggle={{ checked: minutes > 0, onChange: (on) => change(name, on ? INITIAL_MINUTES[name] : 0) }}
            >
              {minutes > 0 && (
                <label className="number-field">
                  {n.afterJoining}
                  <DurationInput
                    label={n.durationOf(n.restrictions[name].name)}
                    emptyLabel={t.common.off}
                    minutes={minutes}
                    onChange={(changed) => change(name, changed)}
                  />
                </label>
              )}
            </SettingRow>
          );
        })}
      </Card>
      <SaveBar draft={draft} />
    </>
  );
}
