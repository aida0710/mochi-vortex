import type { GuildSummary } from '../api/types';

/** サーバーのアイコン。アイコンを設定していないサーバーは、名前の最初の文字を出す */
export function GuildIcon({ guild, large }: { guild: GuildSummary; large?: boolean }) {
  const className = large ? 'guild-icon large' : 'guild-icon';
  if (guild.iconUrl) return <img className={className} src={guild.iconUrl} alt="" />;
  // 絵文字で始まる名前を途中で切らないよう、UTF-16の単位でなく文字の単位で取り出す
  const [initial] = guild.name;
  return (
    <span className={className} aria-hidden="true">
      {initial}
    </span>
  );
}
