import { useState } from 'react';
import type { ChannelExportRequest, ChannelOption } from '../../api/types';
import { useI18n } from '../../i18n/I18nContext';
import { Card } from '../../ui/Card';
import { SettingRow } from '../../ui/SettingRow';

// エクスポートできるチャンネルの種類（ChannelExportCommand.java の EXPORTABLE_TYPES のうち、スレッド以外）
const EXPORTABLE_TYPES = ['TEXT', 'NEWS', 'VOICE', 'STAGE', 'FORUM', 'MEDIA'];
// スレッドを持てて、チャンネル自身にもメッセージがある種類。スレッドを含めるかを選べる
const TYPES_WITH_OPTIONAL_THREADS = ['TEXT', 'NEWS'];
// 自身はメッセージを持たず、投稿（スレッド）だけがある種類
const TYPES_OF_POSTS_ONLY = ['FORUM', 'MEDIA'];

type ChannelExportFormProps = {
  channels: ChannelOption[];
  disabled: boolean;
  onStart: (exportRequest: ChannelExportRequest) => Promise<void>;
};

/** エクスポートするチャンネルを選んで開始するフォーム */
export function ChannelExportForm({ channels, disabled, onStart }: ChannelExportFormProps) {
  const { t } = useI18n();
  const x = t.channelExports;
  const [channelId, setChannelId] = useState('');
  const [includesThreads, setIncludesThreads] = useState(false);
  const [isStarting, setIsStarting] = useState(false);
  const exportable = channels.filter((channel) => EXPORTABLE_TYPES.includes(channel.type));
  const selectedType = exportable.find((channel) => channel.id === channelId)?.type;

  const start = () => {
    setIsStarting(true);
    void onStart({ channelId, includesThreads }).finally(() => setIsStarting(false));
  };

  return (
    <Card title={x.newExport} description={x.newExportDescription}>
      <SettingRow label={x.channel}>
        <select aria-label={x.channel} value={channelId} disabled={disabled} onChange={(event) => setChannelId(event.target.value)}>
          <option value="">{x.selectChannel}</option>
          {exportable.map((channel) => (
            <option key={channel.id} value={channel.id}>
              {channel.type in x.channelKinds ? `${channel.name}（${x.channelKinds[channel.type]}）` : `#${channel.name}`}
            </option>
          ))}
        </select>
      </SettingRow>
      {selectedType && TYPES_WITH_OPTIONAL_THREADS.includes(selectedType) && (
        <SettingRow label={x.includeThreads} hint={x.includeThreadsHint} toggle={{ checked: includesThreads, onChange: setIncludesThreads }} />
      )}
      {selectedType && TYPES_OF_POSTS_ONLY.includes(selectedType) && <p className="card-description">{x.postsAlwaysIncluded}</p>}
      <div className="card-actions">
        <button type="button" className="button primary" disabled={disabled || channelId === '' || isStarting} onClick={start}>
          {x.start}
        </button>
      </div>
    </Card>
  );
}
