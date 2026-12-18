import { saveCustomMessages } from '../../api/client';
import type { CustomMessage } from '../../api/types';
import { useGuildConfig } from '../../config/GuildConfigContext';
import { useDraft } from '../../config/useDraft';
import { Card } from '../../ui/Card';
import { PageHeader } from '../../ui/PageHeader';
import { SaveBar } from '../../ui/SaveBar';
import { SettingRow } from '../../ui/SettingRow';
import { useI18n } from '../../i18n/I18nContext';
import { CustomMessageEditor } from './CustomMessageEditor';
import { StandardLogsCard } from './StandardLogsCard';

// サーバー側の上限（CustomMessageService.MAX_MESSAGES）
const MAX_MESSAGES = 30;

export function CustomMessagesPage() {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const draft = useDraft(config.customMessages, (customMessages) => saveCustomMessages(config.guild.id, customMessages));
  const { messages, pauseJoinsInRaid } = draft.value;
  const [firstEvent] = config.customMessageEvents;

  const setMessages = (changed: CustomMessage[]) => draft.setValue({ ...draft.value, messages: changed });
  const replace = (index: number, changed: CustomMessage) => {
    setMessages(messages.map((message, i) => (i === index ? changed : message)));
  };
  const add = () => {
    setMessages([...messages, { event: firstEvent.event, channelId: null, directMessage: false, template: firstEvent.initialTemplate }]);
  };

  return (
    <>
      <PageHeader title={t.customMessages.title} lead={t.customMessages.lead} />
      <StandardLogsCard messages={messages} maxMessages={MAX_MESSAGES} onAdd={(added) => setMessages([...messages, ...added])} />
      {messages.map((message, index) => (
        <CustomMessageEditor
          key={index}
          number={index + 1}
          message={message}
          onChange={(changed) => replace(index, changed)}
          onDelete={() => setMessages(messages.filter((_, i) => i !== index))}
        />
      ))}
      <button type="button" className="button" onClick={add} disabled={messages.length >= MAX_MESSAGES}>
        {t.customMessages.add}
      </button>
      <div className="page-section">
        <Card>
          <SettingRow
            label={t.customMessages.pauseJoinsInRaid}
            hint={t.customMessages.pauseJoinsInRaidHint}
            toggle={{ checked: pauseJoinsInRaid, onChange: (checked) => draft.setValue({ ...draft.value, pauseJoinsInRaid: checked }) }}
          />
        </Card>
      </div>
      <SaveBar draft={draft} />
    </>
  );
}
