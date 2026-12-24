import { useGuildConfig } from '../../config/GuildConfigContext';
import { useI18n } from '../../i18n/I18nContext';
import { Card } from '../../ui/Card';
import { NotifyChannelSelect } from '../../ui/NotifyChannelSelect';
import { NumberField } from '../../ui/NumberField';
import { SettingRow } from '../../ui/SettingRow';
import { VariableSelect } from '../../ui/VariableSelect';
import { MAX_TEMPLATE_LENGTH, useTemplateInput } from '../../ui/useTemplateInput';
import { LevelFormulaFields } from './LevelFormulaFields';
import { LevelRewardTable } from './LevelRewardTable';
import type { LevelSectionProps } from './LevelsPage';

// サーバー側の上限（LevelSettings.MAX_COOLDOWN_SECONDS）
const MAX_COOLDOWN_SECONDS = 3600;

/** チャットしてからレベルが上がるまでと、上がったときにすること */
export function LevelFlowCard({ levels, onChange }: LevelSectionProps) {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const l = t.levels;
  const { inputRef, insert } = useTemplateInput(levels.message, (message) => onChange({ ...levels, message }));
  return (
    <Card title={l.flow}>
      <ol className="flow">
        <li>
          <div className="flow-head">
            <span className="setting-label">{l.chat}</span>
            <span className="badge">+1 EXP</span>
            <NumberField
              label={l.cooldown}
              prefix={l.cooldown}
              suffix={l.seconds}
              value={levels.cooldownSeconds}
              min={0}
              max={MAX_COOLDOWN_SECONDS}
              onChange={(cooldownSeconds) => onChange({ ...levels, cooldownSeconds })}
            />
          </div>
          <div className="setting-hint">{levels.cooldownSeconds === 0 ? l.noCooldownHint : l.cooldownHint(levels.cooldownSeconds)}</div>
        </li>
        <li>
          <div className="flow-head">
            <span className="setting-label">{l.levelUp}</span>
          </div>
          <LevelFormulaFields levels={levels} onChange={onChange} />
        </li>
        <li>
          <div className="flow-head">
            <span className="setting-label">{l.notify}</span>
            <NotifyChannelSelect
              label={l.notifyChannel}
              channelId={levels.notifyChannelId}
              onChange={(notifyChannelId) => onChange({ ...levels, notifyChannelId })}
            />
          </div>
          {levels.notifyChannelId !== null && (
            <>
              <label className="message-template">
                {l.message}
                <textarea
                  ref={inputRef}
                  rows={2}
                  maxLength={MAX_TEMPLATE_LENGTH}
                  value={levels.message}
                  onChange={(event) => onChange({ ...levels, message: event.target.value })}
                />
              </label>
              <div className="setting-hint">{l.messageHint}</div>
              <div className="message-actions">
                <VariableSelect variables={config.levelMessageVariables} onInsert={insert} />
              </div>
            </>
          )}
        </li>
        <li>
          <div className="flow-head">
            <span className="setting-label">{l.giveRoles}</span>
          </div>
          <div className="setting-hint">{l.giveRolesHint}</div>
          <LevelRewardTable levels={levels} onChange={onChange} />
          {levels.rewards.length > 0 && (
            <SettingRow
              label={l.removePreviousRoles}
              hint={l.removePreviousRolesHint}
              toggle={{
                checked: levels.removesPreviousRewards,
                onChange: (removesPreviousRewards) => onChange({ ...levels, removesPreviousRewards }),
              }}
            />
          )}
        </li>
      </ol>
    </Card>
  );
}
