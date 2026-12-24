import { useGuildConfig } from '../../config/GuildConfigContext';
import { useI18n } from '../../i18n/I18nContext';
import { SettingRow } from '../../ui/SettingRow';
import type { ForumSectionProps } from './ForumsPage';

/** スイッチをオンにしたときに入れる時刻。1日の始めに確認できるようにする */
const INITIAL_HOUR = 9;
const HOURS = Array.from({ length: 24 }, (_, hour) => hour);

/** 返信待ちの投稿の一覧を、毎日何時に送るか */
export function ForumDigestRow({ support, onChange }: ForumSectionProps) {
  const { config } = useGuildConfig();
  const f = useI18n().t.forums;
  if (support.notifyChannelId === null) return <SettingRow label={f.digest} hint={f.digestNeedsChannel} />;

  const { digestHour } = support;
  const change = (hour: number | null) => onChange({ ...support, digestHour: hour });
  return (
    <SettingRow label={f.digest} hint={f.digestHint(config.general.timezone)} toggle={{ checked: digestHour !== null, onChange: (isOn) => change(isOn ? INITIAL_HOUR : null) }}>
      {digestHour !== null && (
        <select aria-label={f.digestHour} value={digestHour} onChange={(event) => change(Number(event.target.value))}>
          {HOURS.map((hour) => (
            <option key={hour} value={hour}>
              {hour}:00
            </option>
          ))}
        </select>
      )}
    </SettingRow>
  );
}
