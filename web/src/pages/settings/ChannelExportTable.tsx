import { channelExportDownloadUrl } from '../../api/client';
import type { ChannelExport } from '../../api/types';
import { formatBytes } from '../../config/fileSize';
import { useI18n } from '../../i18n/I18nContext';
import { isUnfinished } from './useChannelExports';

const MILLISECONDS_PER_SECOND = 1000;
const LOCALES = { ja: 'ja-JP', en: 'en-US' } as const;

type ChannelExportTableProps = {
  guildId: string;
  exports: ChannelExport[];
  onRemove: (exportId: string) => void;
};

/** エクスポートの一覧。進み具合と、ダウンロード・削除のボタンを出す */
export function ChannelExportTable({ guildId, exports, onRemove }: ChannelExportTableProps) {
  const { t, language } = useI18n();
  const x = t.channelExports;
  const dateFormat = new Intl.DateTimeFormat(LOCALES[language], { dateStyle: 'medium', timeStyle: 'short' });
  const formatTime = (epochSeconds: number) => dateFormat.format(new Date(epochSeconds * MILLISECONDS_PER_SECOND));

  const remove = (channelExport: ChannelExport) => {
    // 完了したエクスポートは作り直しに時間がかかるので、消す前に確かめる
    if (isUnfinished(channelExport) || window.confirm(x.confirmDelete(channelExport.channelName))) onRemove(channelExport.id);
  };

  return (
    <table className="export-table">
      <thead>
        <tr>
          <th>{x.channel}</th>
          <th>{x.status}</th>
          <th>{x.messages}</th>
          <th>{x.createdAt}</th>
          <th>{x.expiresAt}</th>
          <th />
        </tr>
      </thead>
      <tbody>
        {exports.map((channelExport) => (
          <tr key={channelExport.id}>
            <td data-label={x.channel}>
              <div>
                #{channelExport.channelName}
                {channelExport.includesThreads && <div className="setting-hint">{x.withThreads}</div>}
              </div>
            </td>
            <td data-label={x.status}>
              <div>
                <span className={channelExport.status === 'COMPLETED' ? 'badge' : channelExport.status === 'FAILED' ? 'badge warning' : 'badge off'}>
                  {x.statuses[channelExport.status]}
                </span>
                {channelExport.status === 'RUNNING' && channelExport.channelsTotal > 1 && (
                  <div className="setting-hint">{x.channelProgress(channelExport.channelsDone, channelExport.channelsTotal)}</div>
                )}
                {channelExport.unsavedFiles > 0 && <div className="setting-hint">{x.unsavedFiles(channelExport.unsavedFiles)}</div>}
              </div>
            </td>
            <td data-label={x.messages}>
              <div>
                {channelExport.messageCount.toLocaleString()}
                {(channelExport.status === 'RUNNING' || channelExport.status === 'COMPLETED') && (
                  <div className="setting-hint">{formatBytes(channelExport.sizeBytes)}</div>
                )}
              </div>
            </td>
            <td data-label={x.createdAt}>
              <div>
                {formatTime(channelExport.createdEpochSeconds)}
                <div className="setting-hint">{channelExport.requesterName}</div>
              </div>
            </td>
            <td data-label={x.expiresAt}>{isUnfinished(channelExport) ? '—' : formatTime(channelExport.expiresEpochSeconds)}</td>
            <td className="export-actions">
              {channelExport.status === 'COMPLETED' && (
                <a className="button primary" href={channelExportDownloadUrl(guildId, channelExport.id)} download>
                  {x.download}
                </a>
              )}
              <button type="button" className="button danger" onClick={() => remove(channelExport)}>
                {isUnfinished(channelExport) ? x.cancel : t.common.delete}
              </button>
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}
