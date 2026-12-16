import { saveCustomMessages } from '../../api/client';
import type { CustomMessage } from '../../api/types';
import { useGuildConfig } from '../../config/GuildConfigContext';
import { useDraft } from '../../config/useDraft';
import { PageHeader } from '../../ui/PageHeader';
import { SaveBar } from '../../ui/SaveBar';
import { useI18n } from '../../i18n/I18nContext';
import { CustomMessageEditor } from './CustomMessageEditor';

// サーバー側の上限（CustomMessageService.MAX_MESSAGES）
const MAX_MESSAGES = 30;

export function CustomMessagesPage() {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const draft = useDraft(config.customMessages, (messages) => saveCustomMessages(config.guild.id, messages));
  const messages = draft.value;
  const [firstEvent] = config.customMessageEvents;

  const replace = (index: number, changed: CustomMessage) => {
    draft.setValue(messages.map((message, i) => (i === index ? changed : message)));
  };
  const add = () => {
    draft.setValue([...messages, { event: firstEvent.event, channelId: null, template: firstEvent.initialTemplate }]);
  };

  return (
    <>
      <PageHeader title={t.customMessages.title} lead={t.customMessages.lead} />
      {messages.map((message, index) => (
        <CustomMessageEditor
          key={index}
          number={index + 1}
          message={message}
          onChange={(changed) => replace(index, changed)}
          onDelete={() => draft.setValue(messages.filter((_, i) => i !== index))}
        />
      ))}
      <button type="button" className="button" onClick={add} disabled={messages.length >= MAX_MESSAGES}>
        {t.customMessages.add}
      </button>
      <SaveBar draft={draft} />
    </>
  );
}
