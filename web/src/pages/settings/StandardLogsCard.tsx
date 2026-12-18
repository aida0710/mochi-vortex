import { useState } from 'react';
import type { CustomMessage, StandardLogGroupName } from '../../api/types';
import { useGuildConfig } from '../../config/GuildConfigContext';
import { buildStandardLogMessages } from '../../config/standardLogs';
import { toggled } from '../../config/toggled';
import { Card } from '../../ui/Card';
import { SettingRow } from '../../ui/SettingRow';
import { TextChannelOptions } from '../../ui/TextChannelOptions';
import { useI18n } from '../../i18n/I18nContext';

type StandardLogsCardProps = {
  /** 下書きのメッセージ。登録済みの組は追加しない */
  messages: CustomMessage[];
  /** 登録できる数の上限 */
  maxMessages: number;
  onAdd: (added: CustomMessage[]) => void;
};

/** 標準のログ（メッセージの編集・削除、メンバーの参加・退出など）を、送信先を選んでまとめて下書きに追加する */
export function StandardLogsCard({ messages, maxMessages, onAdd }: StandardLogsCardProps) {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const c = t.customMessages;
  const s = c.standardLogs;
  const [channelId, setChannelId] = useState('');
  const [groups, setGroups] = useState<StandardLogGroupName[]>(() => config.standardLogGroups.map((option) => option.group));
  const [addedCount, setAddedCount] = useState<number | null>(null);

  const toAdd = channelId
    ? buildStandardLogMessages({
        groups,
        channelId,
        existing: messages,
        groupOptions: config.standardLogGroups,
        eventOptions: config.customMessageEvents,
      })
    : [];
  const isAlreadyAdded = channelId !== '' && groups.length > 0 && toAdd.length === 0;
  const isOverLimit = messages.length + toAdd.length > maxMessages;

  const changeChannel = (changed: string) => {
    setChannelId(changed);
    setAddedCount(null);
  };
  const changeGroups = (changed: StandardLogGroupName[]) => {
    setGroups(changed);
    setAddedCount(null);
  };
  const add = () => {
    onAdd(toAdd);
    setAddedCount(toAdd.length);
  };

  return (
    <Card title={s.title} description={s.description}>
      <SettingRow label={s.channel}>
        <select aria-label={s.channel} value={channelId} onChange={(event) => changeChannel(event.target.value)}>
          <option value="">{c.chooseChannel}</option>
          <TextChannelOptions channels={config.channels} />
        </select>
      </SettingRow>
      <fieldset className="standard-log-groups">
        <legend className="setting-label">{s.groups}</legend>
        <div className="check-list wide">
          {config.standardLogGroups.map(({ group }) => (
            <label key={group}>
              <input
                type="checkbox"
                checked={groups.includes(group)}
                onChange={(event) => changeGroups(toggled(groups, group, event.target.checked))}
              />
              {s.groupNames[group]}
            </label>
          ))}
        </div>
      </fieldset>
      <div className="message-actions">
        <p className="setting-hint" role="status">
          {addedCount !== null ? s.added(addedCount) : isAlreadyAdded ? s.alreadyAdded : isOverLimit ? s.overLimit(maxMessages) : ''}
        </p>
        <button type="button" className="button" onClick={add} disabled={toAdd.length === 0 || isOverLimit}>
          {s.add}
        </button>
      </div>
    </Card>
  );
}
