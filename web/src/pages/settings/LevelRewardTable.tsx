import type { LevelReward } from '../../api/types';
import { useGuildConfig } from '../../config/GuildConfigContext';
import { useI18n } from '../../i18n/I18nContext';
import { NumberField } from '../../ui/NumberField';
import type { LevelSectionProps } from './LevelsPage';

// サーバー側の上限（LevelReward.MAX_LEVEL と LevelSettings.MAX_REWARDS）
const MAX_LEVEL = 1000;
const MAX_REWARDS = 25;
// ロールを追加したときに入れておくレベル
const INITIAL_LEVEL = 5;

/** レベルに達したメンバーに付与するロール */
export function LevelRewardTable({ levels, onChange }: LevelSectionProps) {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const l = t.levels;
  const { rewards } = levels;
  const setRewards = (changed: LevelReward[]) => onChange({ ...levels, rewards: changed });
  const unusedRoles = config.roles.filter(({ id }) => !rewards.some((reward) => reward.roleId === id));
  return (
    <>
      {rewards.length > 0 && (
        <table className="edit-table level-rewards">
          <thead>
            <tr>
              <th>{l.role}</th>
              <th>{l.level}</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {rewards.map((reward) => {
              const role = config.roles.find(({ id }) => id === reward.roleId)!;
              return (
                <tr key={reward.roleId}>
                  <td data-label={l.role}>
                    <span className="role-color" style={{ background: role.color ?? undefined }} />
                    {role.name}
                  </td>
                  <td data-label={l.level}>
                    <NumberField
                      label={`${role.name} ${l.level}`}
                      value={reward.level}
                      min={1}
                      max={MAX_LEVEL}
                      onChange={(level) => setRewards(rewards.map((each) => (each.roleId === reward.roleId ? { ...each, level } : each)))}
                    />
                  </td>
                  <td className="row-actions">
                    <button type="button" className="button danger quiet" onClick={() => setRewards(rewards.filter((each) => each !== reward))}>
                      {t.common.delete}
                    </button>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      )}
      {unusedRoles.length > 0 && rewards.length < MAX_REWARDS && (
        <div className="card-actions">
          <select aria-label={l.addRole} value="" onChange={(event) => setRewards([...rewards, { level: INITIAL_LEVEL, roleId: event.target.value }])}>
            <option value="">{l.addRole}</option>
            {unusedRoles.map(({ id, name }) => (
              <option key={id} value={id}>
                {name}
              </option>
            ))}
          </select>
        </div>
      )}
    </>
  );
}
