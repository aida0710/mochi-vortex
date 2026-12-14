import { useEffect, useState } from 'react';
import { Outlet, useParams } from 'react-router-dom';
import { fetchGuildConfig } from '../api/client';
import type { GuildConfig, User } from '../api/types';
import { GuildConfigContext } from '../config/GuildConfigContext';
import { SiteHeader } from '../ui/SiteHeader';
import { useI18n } from '../i18n/I18nContext';
import { GuildNavigation } from './GuildNavigation';

/** サーバー1つ分の設定画面の枠。設定を読み込み、メニューと各ページを表示する */
export function GuildLayout({ user }: { user: User }) {
  const { t } = useI18n();
  const { guildId } = useParams();
  const [config, setConfig] = useState<GuildConfig | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    setConfig(null);
    setError(null);
    fetchGuildConfig(guildId!)
      .then(setConfig)
      .catch((failure: unknown) => setError(String(failure)));
  }, [guildId]);

  const navigation = <GuildNavigation config={config} />;

  return (
    <>
      <SiteHeader user={user} guild={config?.guild} navigation={navigation} />
      <div className="layout">
        <div className="side-menu">{navigation}</div>
        <main className="content">
          {error && <div className="callout error">{t.nav.loadFailed(error)}</div>}
          {config && (
            <GuildConfigContext.Provider value={{ config, replaceConfig: setConfig }}>
              <Outlet />
            </GuildConfigContext.Provider>
          )}
        </main>
      </div>
    </>
  );
}
