import { Navigate, Route, Routes } from 'react-router-dom';
import { GuildLayout } from './pages/GuildLayout';
import { GuildListPage } from './pages/GuildListPage';
import { LoginPage } from './pages/LoginPage';
import { AutomodPage } from './pages/settings/AutomodPage';
import { ChannelExportsPage } from './pages/settings/ChannelExportsPage';
import { SpamRulesPage } from './pages/settings/SpamRulesPage';
import { CustomMessagesPage } from './pages/settings/CustomMessagesPage';
import { NewMembersPage } from './pages/settings/NewMembersPage';
import { VerifyPage } from './pages/VerifyPage';
import { FiltersPage } from './pages/settings/FiltersPage';
import { ForumsPage } from './pages/settings/ForumsPage';
import { LevelsPage } from './pages/settings/LevelsPage';
import { IgnoresPage } from './pages/settings/IgnoresPage';
import { GeneralPage } from './pages/settings/GeneralPage';
import { InviteWhitelistPage } from './pages/settings/InviteWhitelistPage';
import { OverviewPage } from './pages/settings/OverviewPage';
import { PunishmentsPage } from './pages/settings/PunishmentsPage';
import { useSessionUser } from './session/useSessionUser';
import { SiteHeader } from './ui/SiteHeader';
import { useI18n } from './i18n/I18nContext';

export function App() {
  return (
    <Routes>
      {/* 認証ページは、設定画面にログインしていない人が開く */}
      <Route path="/verify/:guildId" element={<VerifyPage />} />
      <Route path="*" element={<SettingsApp />} />
    </Routes>
  );
}

function SettingsApp() {
  const session = useSessionUser();
  const { t } = useI18n();

  if (session.status === 'loading') return null;
  if (session.status === 'error') {
    return (
      <>
        <SiteHeader />
        <div className="page narrow">
          <div className="callout error">{t.common.connectionFailed(session.message)}</div>
        </div>
      </>
    );
  }
  if (session.status === 'loggedOut') return <LoginPage />;

  return (
    <Routes>
      <Route path="/" element={<GuildListPage user={session.user} />} />
      <Route path="/guilds/:guildId" element={<GuildLayout user={session.user} />}>
        <Route index element={<OverviewPage />} />
        <Route path="general" element={<GeneralPage />} />
        <Route path="custom-messages" element={<CustomMessagesPage />} />
        <Route path="channel-exports" element={<ChannelExportsPage />} />
        <Route path="punishments" element={<PunishmentsPage />} />
        <Route path="automod" element={<AutomodPage />} />
        <Route path="spam-rules" element={<SpamRulesPage />} />
        <Route path="new-members" element={<NewMembersPage />} />
        <Route path="filters" element={<FiltersPage />} />
        <Route path="forums" element={<ForumsPage />} />
        <Route path="levels" element={<LevelsPage />} />
        <Route path="ignores" element={<IgnoresPage />} />
        <Route path="invite-whitelist" element={<InviteWhitelistPage />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
