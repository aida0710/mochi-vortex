import { saveIgnores } from '../../api/client';
import { useGuildConfig } from '../../config/GuildConfigContext';
import { toggled } from '../../config/toggled';
import { useDraft } from '../../config/useDraft';
import { Card } from '../../ui/Card';
import { PageHeader } from '../../ui/PageHeader';
import { RoleCheckList } from '../../ui/RoleCheckList';
import { SaveBar } from '../../ui/SaveBar';
import { useI18n } from '../../i18n/I18nContext';

// メッセージを持たないので、対象外に選ぶ意味が無いチャンネルの種類
const CHANNEL_TYPES_WITHOUT_MESSAGES = ['CATEGORY'];

export function IgnoresPage() {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const draft = useDraft(config.ignores, (ignores) => saveIgnores(config.guild.id, ignores));
  const ignores = draft.value;
  const channels = config.channels.filter((channel) => !CHANNEL_TYPES_WITHOUT_MESSAGES.includes(channel.type));

  return (
    <>
      <PageHeader title={t.ignores.title} lead={t.ignores.lead} />
      <Card title={t.ignores.roles} description={t.ignores.rolesDescription}>
        <RoleCheckList roles={config.roles} selectedIds={ignores.roleIds} onChange={(roleIds) => draft.setValue({ ...ignores, roleIds })} />
      </Card>
      <Card title={t.ignores.channels} description={t.ignores.channelsDescription}>
        <div className="check-list">
          {channels.map((channel) => (
            <label key={channel.id}>
              <input
                type="checkbox"
                checked={ignores.channelIds.includes(channel.id)}
                onChange={(event) =>
                  draft.setValue({ ...ignores, channelIds: toggled(ignores.channelIds, channel.id, event.target.checked) })
                }
              />
              #{channel.name}
            </label>
          ))}
        </div>
      </Card>
      <SaveBar draft={draft} />
    </>
  );
}
