import { useState } from 'react';
import { saveForumSupports } from '../../api/client';
import type { ForumOption, ForumSupport } from '../../api/types';
import { useGuildConfig } from '../../config/GuildConfigContext';
import { useDraft } from '../../config/useDraft';
import { useI18n } from '../../i18n/I18nContext';
import { Card } from '../../ui/Card';
import { PageHeader } from '../../ui/PageHeader';
import { SaveBar } from '../../ui/SaveBar';
import { SettingRow } from '../../ui/SettingRow';
import { ForumFlowCard } from './ForumFlowCard';
import { ForumQuestionsCard } from './ForumQuestionsCard';
import { ForumStaffCard } from './ForumStaffCard';
import { ForumStatusTable } from './ForumStatusTable';

export type ForumSectionProps = { forum: ForumOption; support: ForumSupport; onChange: (support: ForumSupport) => void };

export function ForumsPage() {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const f = t.forums;
  const draft = useDraft(config.forumSupports, (forumSupports) => saveForumSupports(config.guild.id, forumSupports));
  const [selectedId, setSelectedId] = useState(config.forums[0]?.id);
  const forum = config.forums.find(({ id }) => id === selectedId);
  const support = draft.value.find(({ forumId }) => forumId === selectedId);

  if (!forum || !support)
    return (
      <>
        <PageHeader title={f.title} lead={f.lead} />
        <Card>{f.noForums}</Card>
      </>
    );

  const change = (changed: ForumSupport) => draft.setValue(draft.value.map((each) => (each.forumId === changed.forumId ? changed : each)));
  const section = { forum, support, onChange: change };
  return (
    <>
      <PageHeader title={f.title} lead={f.lead} />
      <div className="tabs" role="tablist">
        {config.forums.map(({ id, name }) => (
          <button key={id} type="button" role="tab" aria-selected={id === selectedId} onClick={() => setSelectedId(id)}>
            {name}
            {draft.value.some((each) => each.forumId === id && each.enabled) && <span className="badge">{t.common.on}</span>}
          </button>
        ))}
      </div>
      <Card>
        <SettingRow
          label={f.enable(forum.name)}
          hint={f.enableHint}
          toggle={{ checked: support.enabled, onChange: (enabled) => change({ ...support, enabled }) }}
        />
      </Card>
      {support.enabled && (
        <>
          <ForumFlowCard {...section} />
          <ForumStatusTable {...section} />
          <ForumQuestionsCard {...section} />
          <ForumStaffCard {...section} />
        </>
      )}
      <SaveBar draft={draft} />
    </>
  );
}
