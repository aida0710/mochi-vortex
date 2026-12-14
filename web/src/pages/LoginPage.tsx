import { AddToServerLink } from '../ui/AddToServerLink';
import { Credits } from '../ui/Credits';
import { PrivacyNote } from '../ui/PrivacyNote';
import { SiteHeader } from '../ui/SiteHeader';
import { useI18n } from '../i18n/I18nContext';

export function LoginPage() {
  const { t } = useI18n();
  const loginFailed = new URLSearchParams(window.location.search).get('login') === 'failed';
  return (
    <>
      <SiteHeader />
      <div className="page narrow">
        <h1>{t.login.title}</h1>
        <p className="lead">{t.login.lead}</p>
        {loginFailed && <div className="callout error">{t.login.failed}</div>}
        <div className="login-actions">
          <a className="button discord" href="/auth/login">
            {t.login.button}
          </a>
          <AddToServerLink />
        </div>
        <PrivacyNote text={t.login.scopeNote} />
        <Credits />
      </div>
    </>
  );
}
