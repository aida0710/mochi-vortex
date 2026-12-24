import { saveLevels } from '../../api/client';
import type { Levels } from '../../api/types';
import { useGuildConfig } from '../../config/GuildConfigContext';
import { useDraft } from '../../config/useDraft';
import { useI18n } from '../../i18n/I18nContext';
import { Card } from '../../ui/Card';
import { ChannelCheckList } from '../../ui/ChannelCheckList';
import { PageHeader } from '../../ui/PageHeader';
import { SaveBar } from '../../ui/SaveBar';
import { SettingRow } from '../../ui/SettingRow';
import { LevelFlowCard } from './LevelFlowCard';

export type LevelSectionProps = { levels: Levels; onChange: (levels: Levels) => void };

export function LevelsPage() {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const l = t.levels;
  const draft = useDraft(config.levels, (levels) => saveLevels(config.guild.id, levels));
  const levels = draft.value;
  return (
    <>
      <PageHeader title={l.title} lead={l.lead} />
      <Card>
        <SettingRow label={l.enable} hint={l.enableHint} toggle={{ checked: levels.enabled, onChange: (enabled) => draft.setValue({ ...levels, enabled }) }} />
      </Card>
      {levels.enabled && (
        <>
          <LevelFlowCard levels={levels} onChange={draft.setValue} />
          <Card title={l.excluded} description={l.excludedDescription}>
            <ChannelCheckList
              channels={config.channels}
              selectedIds={levels.excludedChannelIds}
              onChange={(excludedChannelIds) => draft.setValue({ ...levels, excludedChannelIds })}
            />
          </Card>
        </>
      )}
      <SaveBar draft={draft} />
    </>
  );
}
