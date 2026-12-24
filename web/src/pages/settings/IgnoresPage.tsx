import { saveIgnores } from '../../api/client';
import { useGuildConfig } from '../../config/GuildConfigContext';
import { useDraft } from '../../config/useDraft';
import { Card } from '../../ui/Card';
import { ChannelCheckList } from '../../ui/ChannelCheckList';
import { PageHeader } from '../../ui/PageHeader';
import { RoleCheckList } from '../../ui/RoleCheckList';
import { SaveBar } from '../../ui/SaveBar';
import { useI18n } from '../../i18n/I18nContext';

export function IgnoresPage() {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const draft = useDraft(config.ignores, (ignores) => saveIgnores(config.guild.id, ignores));
  const ignores = draft.value;

  return (
    <>
      <PageHeader title={t.ignores.title} lead={t.ignores.lead} />
      <Card title={t.ignores.roles} description={t.ignores.rolesDescription}>
        <RoleCheckList roles={config.roles} selectedIds={ignores.roleIds} onChange={(roleIds) => draft.setValue({ ...ignores, roleIds })} />
      </Card>
      <Card title={t.ignores.channels} description={t.ignores.channelsDescription}>
        <ChannelCheckList
          channels={config.channels}
          selectedIds={ignores.channelIds}
          onChange={(channelIds) => draft.setValue({ ...ignores, channelIds })}
        />
      </Card>
      <SaveBar draft={draft} />
    </>
  );
}
