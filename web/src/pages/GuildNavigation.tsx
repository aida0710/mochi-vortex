import { NavLink } from 'react-router-dom';
import type { GuildConfig } from '../api/types';
import { useI18n } from '../i18n/I18nContext';

/** サーバーの設定ページの一覧。設定を読み込むまでは件数を出さない */
export function GuildNavigation({ config }: { config: GuildConfig | null }) {
  const { t } = useI18n();
  return (
    <nav className="guild-navigation">
      <NavLink to="." end>
        {t.nav.overview}
      </NavLink>
      <div className="guild-navigation-group">{t.nav.groupServer}</div>
      <NavLink to="general">{t.nav.general}</NavLink>
      <NavLink to="custom-messages">
        {t.nav.customMessages} {config && <span className="badge off">{config.customMessages.messages.length}</span>}
      </NavLink>
      <NavLink to="channel-exports">{t.nav.channelExports}</NavLink>
      <div className="guild-navigation-group">{t.nav.groupProtection}</div>
      <NavLink to="punishments">
        {t.nav.punishments} {config && <span className="badge off">{config.punishments.length}</span>}
      </NavLink>
      <NavLink to="automod">{t.nav.automod}</NavLink>
      <NavLink to="spam-rules">{t.nav.spamRules}</NavLink>
      <NavLink to="new-members">{t.nav.newMembers}</NavLink>
      <NavLink to="filters">
        {t.nav.filters} {config && <span className="badge off">{config.filters.length}</span>}
      </NavLink>
      <NavLink to="ignores">{t.nav.ignores}</NavLink>
      <NavLink to="invite-whitelist">{t.nav.inviteWhitelist}</NavLink>
      <div className="guild-navigation-group">{t.nav.groupCommunity}</div>
      <NavLink to="forums">
        {t.nav.forums} {config && <span className="badge off">{config.forumSupports.filter((support) => support.enabled).length}</span>}
      </NavLink>
      <NavLink to="levels">{t.nav.levels}</NavLink>
    </nav>
  );
}
