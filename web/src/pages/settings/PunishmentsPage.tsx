import { savePunishments } from '../../api/client';
import { PUNISHMENT_ACTIONS, type Punishment, type PunishmentAction } from '../../api/types';
import { minutesToInput, parseMinutes } from '../../config/duration';
import { useGuildConfig } from '../../config/GuildConfigContext';
import { isTimedAction } from '../../config/punishmentAction';
import { useDraft } from '../../config/useDraft';
import { Card } from '../../ui/Card';
import { NumberField } from '../../ui/NumberField';
import { PageHeader } from '../../ui/PageHeader';
import { SaveBar } from '../../ui/SaveBar';
import { useI18n } from '../../i18n/I18nContext';

// サーバー側の上限（PunishmentManager.MAX_STRIKES、MAX_SET）
const MAX_STRIKES = 100;
const MAX_PUNISHMENTS = 20;

export function PunishmentsPage() {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const draft = useDraft(config.punishments, (punishments) => savePunishments(config.guild.id, punishments));
  const punishments = draft.value;

  const update = (index: number, change: Partial<Punishment>) => {
    draft.setValue(punishments.map((punishment, i) => (i === index ? { ...punishment, ...change } : punishment)));
  };

  const addPunishment = () => {
    const highest = Math.max(0, ...punishments.map((punishment) => punishment.strikes));
    draft.setValue([...punishments, { strikes: Math.min(MAX_STRIKES, highest + 1), action: 'MUTE', minutes: 0 }]);
  };

  return (
    <>
      <PageHeader title={t.punishments.title} lead={t.punishments.lead} />
      <Card description={t.punishments.durationNote}>
        {punishments.length === 0 ? (
          <div className="callout">{t.punishments.empty}</div>
        ) : (
          <div className="table-scroll">
            <table className="edit-table punishments">
              <thead>
                <tr>
                  <th>{t.punishments.strikes}</th>
                  <th className="action">{t.punishments.action}</th>
                  <th>{t.punishments.duration}</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {punishments.map((punishment, index) => (
                  <tr key={index}>
                    <td data-label={t.punishments.strikes}>
                      <NumberField
                        label={t.punishments.strikeCount}
                        value={punishment.strikes}
                        min={1}
                        max={MAX_STRIKES}
                        onChange={(strikes) => update(index, { strikes })}
                      />
                    </td>
                    <td className="action" data-label={t.punishments.action}>
                      <select
                        aria-label={t.punishments.action}
                        value={punishment.action}
                        onChange={(event) => {
                          const action = event.target.value as PunishmentAction;
                          update(index, { action, minutes: isTimedAction(action) ? punishment.minutes : 0 });
                        }}
                      >
                        {PUNISHMENT_ACTIONS.map((action) => (
                          <option key={action} value={action}>
                            {t.punishments.actions[action]}
                          </option>
                        ))}
                      </select>
                    </td>
                    <td data-label={t.punishments.duration}>
                      <DurationInput
                        label={t.punishments.duration}
                        permanentLabel={t.punishments.permanent}
                        minutes={punishment.minutes}
                        disabled={!isTimedAction(punishment.action)}
                        onChange={(minutes) => update(index, { minutes })}
                      />
                    </td>
                    <td className="row-actions">
                      <button
                        type="button"
                        className="button danger"
                        onClick={() => draft.setValue(punishments.filter((_, i) => i !== index))}
                      >
                        {t.common.delete}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <div className="card-actions">
          <button type="button" className="button" onClick={addPunishment} disabled={punishments.length >= MAX_PUNISHMENTS}>
            {t.punishments.add}
          </button>
        </div>
      </Card>
      <SaveBar draft={draft} />
    </>
  );
}

type DurationInputProps = {
  /** 読み上げ用の名前 */
  label: string;
  /** 空欄（無期限）のときに薄く出す文字 */
  permanentLabel: string;
  minutes: number;
  disabled: boolean;
  onChange: (minutes: number) => void;
};

/** 期間の入力欄。読み取れた入力だけを親に渡す */
function DurationInput({ label, permanentLabel, minutes, disabled, onChange }: DurationInputProps) {
  return (
    <input
      type="text"
      className="short"
      aria-label={label}
      placeholder={disabled ? '—' : permanentLabel}
      disabled={disabled}
      defaultValue={minutesToInput(minutes)}
      // 保存や「元に戻す」で値が外から変わったら、入力欄を作り直して表示を合わせる
      key={`${disabled}-${minutes}`}
      onBlur={(event) => {
        const parsed = parseMinutes(event.target.value);
        if (parsed === null) event.target.value = minutesToInput(minutes);
        else onChange(parsed);
      }}
    />
  );
}
