import { useGuildConfig } from '../config/GuildConfigContext';
import { useI18n } from '../i18n/I18nContext';
import { TextChannelOptions } from './TextChannelOptions';

type NotifyChannelSelectProps = {
  label: string;
  /** 通知しないなら null */
  channelId: string | null;
  onChange: (channelId: string | null) => void;
};

/** 通知先のチャンネルの選択欄。「通知しない」も選べる */
export function NotifyChannelSelect({ label, channelId, onChange }: NotifyChannelSelectProps) {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const isHidden = channelId !== null && !config.channels.some(({ id }) => id === channelId);
  return (
    <select aria-label={label} value={channelId ?? ''} onChange={(event) => onChange(event.target.value || null)}>
      <option value="">{t.common.noNotification}</option>
      {isHidden && <option value={channelId}>{t.common.hiddenChannel}</option>}
      <TextChannelOptions channels={config.channels} />
    </select>
  );
}
