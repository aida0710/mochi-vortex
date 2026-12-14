import { DATA_HANDLING_PATH } from './docsPaths';
import { useI18n } from '../i18n/I18nContext';

/** 取得・保存する情報の要約と、詳しい説明へのリンク */
export function PrivacyNote({ text }: { text: string }) {
  const { t } = useI18n();
  return (
    <p className="privacy-note">
      {text} <a href={DATA_HANDLING_PATH}>{t.dataHandling}</a>
    </p>
  );
}
