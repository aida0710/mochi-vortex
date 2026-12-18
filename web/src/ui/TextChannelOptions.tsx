import type { ChannelOption } from '../api/types';
import { useI18n } from '../i18n/I18nContext';

/**
 * モデレーションログやカスタムメッセージの送信先にする、テキストチャンネルの選択肢。
 * Botに必要な権限が無いチャンネルは、選べなくして理由を添える
 */
export function TextChannelOptions({ channels }: { channels: ChannelOption[] }) {
  const { t } = useI18n();
  return (
    <>
      {channels
        .filter((channel) => channel.type === 'TEXT')
        .map((channel) => (
          <option key={channel.id} value={channel.id} disabled={!channel.canHoldLog}>
            #{channel.name}
            {channel.canHoldLog ? '' : t.common.missingPermissions}
          </option>
        ))}
    </>
  );
}
