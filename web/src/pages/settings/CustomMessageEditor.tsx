import { useRef } from 'react';
import type { CustomMessage, CustomMessageEventName } from '../../api/types';
import { useGuildConfig } from '../../config/GuildConfigContext';
import { Card } from '../../ui/Card';
import { InsertSelect } from '../../ui/InsertSelect';
import { useI18n } from '../../i18n/I18nContext';

// サーバー側の上限（MessageTemplate.MAX_LENGTH）
const MAX_TEMPLATE_LENGTH = 1500;
// 送信先の選択欄で、本人へのDMを表す値（チャンネルのIDは数字なので重ならない）
const DIRECT_MESSAGE = 'direct-message';
// 本人へのDMを選べるイベント（退出した人などには、BotからDMを送れない）
const DIRECT_MESSAGE_EVENT: CustomMessageEventName = 'memberJoin';

type CustomMessageEditorProps = {
  /** 何件目か（1から）。サーバーが返すエラーの「N件目」と同じ番号 */
  number: number;
  message: CustomMessage;
  onChange: (message: CustomMessage) => void;
  onDelete: () => void;
};

/** カスタムメッセージ1件の編集欄 */
export function CustomMessageEditor({ number, message, onChange, onDelete }: CustomMessageEditorProps) {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const c = t.customMessages;
  const templateInput = useRef<HTMLTextAreaElement>(null);
  const eventOption = config.customMessageEvents.find((option) => option.event === message.event)!;
  const textChannels = config.channels.filter((channel) => channel.type === 'TEXT');
  const isChannelHidden = message.channelId !== null && !textChannels.some((channel) => channel.id === message.channelId);

  const changeEvent = (event: CustomMessageEventName) => {
    // 文面を編集していなければ、選んだイベントの最初の文面に入れ替える
    const isUntouched = message.template === eventOption.initialTemplate;
    const next = config.customMessageEvents.find((option) => option.event === event)!;
    onChange({ ...message, event, directMessage: message.directMessage && event === DIRECT_MESSAGE_EVENT, template: isUntouched ? next.initialTemplate : message.template });
  };

  const changeDestination = (destination: string) => {
    const directMessage = destination === DIRECT_MESSAGE;
    onChange({ ...message, directMessage, channelId: directMessage ? null : destination || null });
  };

  const insert = (text: string) => {
    const input = templateInput.current!;
    const { selectionStart, selectionEnd } = input;
    const template = message.template.slice(0, selectionStart) + text + message.template.slice(selectionEnd);
    if (template.length > MAX_TEMPLATE_LENGTH) return;
    onChange({ ...message, template });
    // 書き換えた文面が入力欄に反映されてから、挿入した文字の後ろにカーソルを置く
    requestAnimationFrame(() => {
      input.focus();
      input.setSelectionRange(selectionStart + text.length, selectionStart + text.length);
    });
  };

  return (
    <Card title={c.messageTitle(number)}>
      <div className="message-fields">
        <label>
          {c.event}
          <select value={message.event} onChange={(event) => changeEvent(event.target.value as CustomMessageEventName)}>
            {config.customMessageEvents.map(({ event }) => (
              <option key={event} value={event}>
                {c.events[event]}
              </option>
            ))}
          </select>
        </label>
        <label>
          {c.channel}
          <select value={message.directMessage ? DIRECT_MESSAGE : (message.channelId ?? '')} onChange={(event) => changeDestination(event.target.value)}>
            <option value="">{c.chooseChannel}</option>
            {message.event === DIRECT_MESSAGE_EVENT && <option value={DIRECT_MESSAGE}>{c.directMessage}</option>}
            {isChannelHidden && <option value={message.channelId!}>{c.hiddenChannel}</option>}
            {textChannels.map((channel) => (
              <option key={channel.id} value={channel.id} disabled={!channel.canHoldLog}>
                #{channel.name}
                {channel.canHoldLog ? '' : t.logs.missingPermissions}
              </option>
            ))}
          </select>
        </label>
      </div>
      <label className="message-template">
        {c.template}
        <textarea
          ref={templateInput}
          rows={4}
          maxLength={MAX_TEMPLATE_LENGTH}
          value={message.template}
          onChange={(event) => onChange({ ...message, template: event.target.value })}
        />
      </label>
      {c.attachments[message.event] && <p className="setting-hint">{c.attachments[message.event]}</p>}
      {message.directMessage && <p className="setting-hint">{c.directMessageNote}</p>}
      <div className="message-actions">
        <InsertSelect
          label={c.insertVariable}
          options={eventOption.variables.map((name) => ({ text: `{${name}}`, label: `${c.variables[name]} {${name}}` }))}
          onInsert={insert}
        />
        <InsertSelect
          label={c.insertMention}
          options={[
            { text: '@everyone', label: '@everyone' },
            { text: '@here', label: '@here' },
            ...config.roles.map((role) => ({ text: `<@&${role.id}>`, label: `@${role.name}` })),
          ]}
          onInsert={insert}
        />
        <button type="button" className="button danger" onClick={onDelete}>
          {t.common.delete}
        </button>
      </div>
    </Card>
  );
}
