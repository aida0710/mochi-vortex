import { useState, type ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { logout } from '../api/client';
import type { GuildSummary, User } from '../api/types';
import { LANGUAGES, useI18n, type Language } from '../i18n/I18nContext';
import { GuildIcon } from './GuildIcon';
import { MobileMenu } from './MobileMenu';
import { applyTheme, currentTheme } from './theme';

type SiteHeaderProps = {
  user?: User;
  /** 設定を開いているサーバー */
  guild?: GuildSummary;
  /** 狭い画面で、ハンバーガーメニューの中に出すページの一覧 */
  navigation?: ReactNode;
};

function logoutAndReload(): void {
  void logout().finally(() => window.location.assign('/'));
}

export function SiteHeader({ user, guild, navigation }: SiteHeaderProps) {
  const { t, language, setLanguage } = useI18n();
  const [theme, setTheme] = useState(currentTheme);

  const toggleTheme = () => {
    const next = theme === 'dark' ? 'light' : 'dark';
    applyTheme(next);
    setTheme(next);
  };

  // 広い画面ではヘッダーに、狭い画面ではハンバーガーメニューの中に、同じものを出す
  const guildSwitch = guild && (
    <Link to="/" className="guild-switch" title={t.common.switchGuild}>
      <GuildIcon guild={guild} />
      <span className="guild-switch-name">{guild.name}</span>
    </Link>
  );
  const controls = (
    <>
      <select
        className="language-select"
        aria-label={t.common.displayLanguage}
        value={language}
        onChange={(event) => setLanguage(event.target.value as Language)}
      >
        {(Object.keys(LANGUAGES) as Language[]).map((code) => (
          <option key={code} value={code}>
            {LANGUAGES[code].languageName}
          </option>
        ))}
      </select>
      <button type="button" className="button quiet" onClick={toggleTheme}>
        {theme === 'dark' ? t.common.themeLight : t.common.themeDark}
      </button>
      {user && (
        <>
          <span className="session-user" title={user.name}>
            <img className="avatar" src={user.avatarUrl} alt="" />
            <span className="session-user-name">{user.name}</span>
          </span>
          <button type="button" className="button quiet" onClick={logoutAndReload}>
            {t.common.logout}
          </button>
        </>
      )}
    </>
  );

  return (
    <header className="site-header">
      <Link to="/" className="brand">
        <img className="brand-mark" src="/icon.png" alt="" />
        Mochi Vortex
      </Link>
      <div className="header-controls">
        {guildSwitch}
        {controls}
      </div>
      <MobileMenu>
        {guildSwitch}
        {navigation}
        <div className="mobile-menu-controls">{controls}</div>
      </MobileMenu>
    </header>
  );
}
