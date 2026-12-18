import { useState } from 'react';
import { formatMinutes } from '../../config/duration';
import { useGuildConfig } from '../../config/GuildConfigContext';
import { isTimedAction } from '../../config/punishmentAction';
import { Card } from '../../ui/Card';
import { PageHeader } from '../../ui/PageHeader';
import { useI18n } from '../../i18n/I18nContext';
import { RecommendedCard } from './RecommendedCard';

// AutoModの基本ルールの数（招待、リファラル、連投、行数、メンション、@everyone、コピペ、自動レイドモード、名前）
const BASIC_RULE_COUNT = 9;

export function OverviewPage() {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const { automod, general } = config;
  const modLogChannel = config.channels.find((channel) => channel.id === general.modLogChannelId);
  // 設定を始めていないサーバーでは一番上に、意図して無効にしているルールがあるサーバーでは一番下に出す。
  // 適用の結果を同じ場所に出せるよう、ページを開いたときに決める
  const [isRecommendedFirst] = useState(config.punishments.length === 0);
  const enabledRules = [
    automod.inviteStrikes > 0,
    automod.referralStrikes > 0,
    automod.duplicateStrikes > 0,
    automod.maxLines > 0,
    automod.maxMentions > 0 || automod.maxRoleMentions > 0,
    automod.everyoneStrikes > 0,
    automod.copypastaStrikes > 0,
    automod.raidJoins > 0,
    automod.dehoistCharacter !== '',
  ].filter(Boolean).length;

  return (
    <>
      <PageHeader title={t.overview.title} lead={t.overview.lead(config.guild.name)} />
      {isRecommendedFirst && <RecommendedCard />}
      <div className="stat-grid">
        <Card>
          <div className="stat-number">
            {enabledRules} / {BASIC_RULE_COUNT}
          </div>
          <div className="stat-title">{t.overview.enabledRules}</div>
        </Card>
        <Card>
          <div className="stat-number">{config.punishments.length}</div>
          <div className="stat-title">{t.overview.punishmentCount}</div>
        </Card>
        <Card>
          <div className="stat-number">{config.filters.length}</div>
          <div className="stat-title">{t.overview.filters}</div>
        </Card>
        <Card>
          <div className="stat-number">{config.raidMode ? t.common.on : t.common.off}</div>
          <div className="stat-title">{t.overview.raidMode}</div>
        </Card>
      </div>
      <Card title={t.overview.modLog}>
        <table>
          <thead>
            <tr>
              <th>{t.overview.channel}</th>
              <th>{t.overview.logStatus}</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <td>{modLogChannel ? `#${modLogChannel.name}` : general.modLogChannelId ? t.common.hiddenChannel : '—'}</td>
              <td>
                {!general.modLogChannelId ? (
                  <span className="badge off">{t.overview.logNotSet}</span>
                ) : !modLogChannel ? (
                  '—'
                ) : modLogChannel.canHoldLog ? (
                  <span className="badge">{t.overview.logEnabled}</span>
                ) : (
                  <span className="badge warning">{t.overview.logMissingPermissions}</span>
                )}
              </td>
            </tr>
          </tbody>
        </table>
      </Card>
      {config.punishments.length > 0 && (
        <Card title={t.overview.punishments}>
          <table>
            <thead>
              <tr>
                <th>{t.overview.strikes}</th>
                <th>{t.overview.punishment}</th>
                <th>{t.overview.duration}</th>
              </tr>
            </thead>
            <tbody>
              {config.punishments.map((punishment) => (
                <tr key={punishment.strikes}>
                  <td>{punishment.strikes}</td>
                  <td>{t.punishments.actions[punishment.action]}</td>
                  <td>{isTimedAction(punishment.action) ? formatMinutes(punishment.minutes, t.duration) : '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}
      {!isRecommendedFirst && <RecommendedCard />}
    </>
  );
}
