import { useGuildConfig } from '../../config/GuildConfigContext';
import { useI18n } from '../../i18n/I18nContext';
import { Card } from '../../ui/Card';
import { PageHeader } from '../../ui/PageHeader';
import { ChannelExportForm } from './ChannelExportForm';
import { ChannelExportTable } from './ChannelExportTable';
import { useChannelExports } from './useChannelExports';

export function ChannelExportsPage() {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const x = t.channelExports;
  const { exports, loadError, actionError, start, remove } = useChannelExports(config.guild.id);

  return (
    <>
      <PageHeader title={x.title} lead={x.lead} />
      {loadError && <div className="callout error">{x.loadFailed(loadError)}</div>}
      {exports && !exports.enabled && <div className="callout">{x.disabled}</div>}
      {actionError && <div className="callout error">{x.actionFailed(actionError)}</div>}
      {exports && (
        <>
          <ChannelExportForm channels={config.channels} disabled={!exports.enabled} onStart={start} />
          <Card title={x.list} description={x.listDescription(exports.retentionDays, exports.maxArchiveMegabytes, exports.maxExports)}>
            <p className="card-description">{x.visibility}</p>
            {exports.exports.length === 0 ? (
              <p className="card-description">{x.empty}</p>
            ) : (
              <ChannelExportTable guildId={config.guild.id} exports={exports.exports} onRemove={remove} />
            )}
          </Card>
        </>
      )}
    </>
  );
}
