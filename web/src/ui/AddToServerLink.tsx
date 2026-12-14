import { useI18n } from '../i18n/I18nContext';

// Botのサーバーが、自分のBotを追加するDiscordのページへ移す
const INVITE_PATH = '/invite';

/** Botを自分のサーバーに追加するボタン */
export function AddToServerLink() {
  const { t } = useI18n();
  return (
    <a className="button" href={INVITE_PATH}>
      {t.addToServer}
    </a>
  );
}
