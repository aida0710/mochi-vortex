import { Link } from 'react-router-dom';
import { useGuildConfig } from '../../config/GuildConfigContext';
import { useI18n } from '../../i18n/I18nContext';

/** 処罰を1つも設定していないときの注意と、処罰のページへのリンク */
export function NoPunishmentsCallout() {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  if (config.punishments.length > 0) return null;
  return (
    <div className="callout">
      {t.common.noPunishments} <Link to={`/guilds/${config.guild.id}/punishments`}>{t.common.setPunishments}</Link>
    </div>
  );
}
