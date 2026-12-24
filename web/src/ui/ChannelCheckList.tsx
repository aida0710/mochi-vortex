import type { ChannelOption } from '../api/types';
import { toggled } from '../config/toggled';

// メッセージを持たないので、対象外に選ぶ意味が無いチャンネルの種類
const CHANNEL_TYPES_WITHOUT_MESSAGES = ['CATEGORY'];

type ChannelCheckListProps = { channels: ChannelOption[]; selectedIds: string[]; onChange: (selectedIds: string[]) => void };

/** メッセージを対象外にするチャンネルを、複数選ぶチェックボックスの一覧 */
export function ChannelCheckList({ channels, selectedIds, onChange }: ChannelCheckListProps) {
  return (
    <div className="check-list">
      {channels
        .filter((channel) => !CHANNEL_TYPES_WITHOUT_MESSAGES.includes(channel.type))
        .map((channel) => (
          <label key={channel.id}>
            <input
              type="checkbox"
              checked={selectedIds.includes(channel.id)}
              onChange={(event) => onChange(toggled(selectedIds, channel.id, event.target.checked))}
            />
            #{channel.name}
          </label>
        ))}
    </div>
  );
}
