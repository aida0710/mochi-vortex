import { useState } from 'react';
import { Link } from 'react-router-dom';
import { applyRecommended } from '../../api/client';
import type { AutomodConfig } from '../../api/types';
import { formatMinutes } from '../../config/duration';
import { useGuildConfig } from '../../config/GuildConfigContext';
import { isTimedAction } from '../../config/punishmentAction';
import { useI18n } from '../../i18n/I18nContext';
import type { Catalog } from '../../i18n/ja';
import { Card } from '../../ui/Card';

/** @returns 推奨設定を適用すると有効になるルールの名前 */
function rulesToEnable(current: AutomodConfig, recommended: AutomodConfig, labels: Catalog['automod']): string[] {
  const ruleNames: Partial<Record<keyof AutomodConfig, string>> = {
    inviteStrikes: labels.invites,
    referralStrikes: labels.referrals,
    duplicateStrikes: labels.duplicates,
    maxLines: labels.maxLines,
    maxMentions: labels.maxUserMentions,
    maxRoleMentions: labels.maxRoleMentions,
    copypastaStrikes: labels.copypastas,
    raidJoins: labels.autoRaid,
    dehoistCharacter: labels.dehoist,
  };
  return (Object.keys(ruleNames) as (keyof AutomodConfig)[]).filter((key) => current[key] !== recommended[key]).map((key) => ruleNames[key]!);
}

/** 推奨設定で変わる項目と、適用するボタン。変わる項目が無ければ何も出さない */
export function RecommendedCard() {
  const { config, replaceConfig } = useGuildConfig();
  const { t } = useI18n();
  const r = t.recommended;
  const [isApplying, setIsApplying] = useState(false);
  const [isApplied, setIsApplied] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const rules = rulesToEnable(config.automod, config.recommended.automod, t.automod);
  const punishments = config.punishments.length === 0 ? config.recommended.punishments : [];

  const apply = () => {
    setIsApplying(true);
    setError(null);
    applyRecommended(config.guild.id)
      .then((applied) => {
        replaceConfig(applied);
        setIsApplied(true);
      })
      .catch((failure: unknown) => setError(failure instanceof Error ? failure.message : String(failure)))
      .finally(() => setIsApplying(false));
  };

  if (isApplied) {
    return (
      <div className="callout success" role="status">
        {r.applied}{' '}
        {!config.general.modLogChannelId && (
          <>
            {r.noModLog} <Link to={`/guilds/${config.guild.id}/general`}>{r.setModLog}</Link>
          </>
        )}
      </div>
    );
  }
  if (rules.length === 0 && punishments.length === 0) return null;
  return (
    <Card title={r.title} description={r.description}>
      {punishments.length > 0 && (
        <>
          <h3 className="recommended-heading">{r.punishments}</h3>
          <ul className="recommended-list">
            {punishments.map(({ strikes, action, minutes }) => (
              <li key={strikes}>
                {r.punishment(strikes, t.punishments.actions[action])}
                {isTimedAction(action) && ` ${formatMinutes(minutes, t.duration)}`}
              </li>
            ))}
          </ul>
        </>
      )}
      {rules.length > 0 && (
        <>
          <h3 className="recommended-heading">{r.rules}</h3>
          <ul className="recommended-list">
            {rules.map((name) => (
              <li key={name}>{name}</li>
            ))}
          </ul>
        </>
      )}
      {error !== null && <div className="callout error">{r.failed(error)}</div>}
      <button type="button" className="button primary" onClick={apply} disabled={isApplying}>
        {isApplying ? r.applying : r.apply}
      </button>
    </Card>
  );
}
