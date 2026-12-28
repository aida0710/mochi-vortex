// サーバー（GuildConfigApi.java）とやり取りする設定の形。IDはすべて文字列。

export type User = { id: string; name: string; avatarUrl: string };

export type GuildSummary = { id: string; name: string; iconUrl: string | null; memberCount: number };

export type ChannelOption = { id: string; name: string; type: string; canHoldLog: boolean };

export type RoleOption = {
  id: string;
  name: string;
  color: string | null;
  /** レベルが上がった人などに、Botが自動で付与するロールとして選べるならtrue */
  grantable: boolean;
};

export type GeneralConfig = {
  moderatorRoleIds: string[];
  mutedRoleId: string | null;
  timezone: string;
  /** Botがこのサーバーで返す文の言語（設定画面の表示の言語とは別） */
  botLanguage: string;
  /** モデレーションログの出力先のチャンネルID。出していなければ null */
  modLogChannelId: string | null;
};

/** 0（dehoistCharacter は空文字）は、その検査が無効であることを表す */
export type AutomodConfig = {
  inviteStrikes: number;
  referralStrikes: number;
  copypastaStrikes: number;
  everyoneStrikes: number;
  maxLines: number;
  maxMentions: number;
  maxRoleMentions: number;
  duplicateStrikes: number;
  duplicateDeleteThreshold: number;
  duplicateStrikeThreshold: number;
  dehoistCharacter: string;
  raidJoins: number;
  raidSeconds: number;
  resolveLinks: boolean;
};

export const PUNISHMENT_ACTIONS = ['MUTE', 'KICK', 'SOFTBAN', 'SILENTBAN', 'BAN'] as const;
export type PunishmentAction = (typeof PUNISHMENT_ACTIONS)[number];

/** minutes は MUTE と BAN の期間（分）。0 は無期限 */
export type Punishment = { strikes: number; action: PunishmentAction; minutes: number };

/** 推奨設定を適用したあとの設定。設定済みの項目は、いまの値のまま入る */
export type RecommendedConfig = { punishments: Punishment[]; automod: AutomodConfig };

export type FilterDefinition = { name: string; strikes: number; content: string };

export type IgnoreConfig = { roleIds: string[]; channelIds: string[] };

/** 追加の検査の名前（サーバーの SpamRule の key） */
export const SPAM_RULES = ['emojis', 'caps', 'zalgo', 'links', 'attachments', 'flood'] as const;
export type SpamRuleName = (typeof SPAM_RULES)[number];
/** strikes が0なら無効。上限の無い検査では limit は0 */
export type SpamRuleSetting = { limit: number; strikes: number };
export type SpamRules = Record<SpamRuleName, SpamRuleSetting>;

/** カスタムメッセージのきっかけになるイベント（サーバーの CustomMessageEvent の key） */
export type CustomMessageEventName =
  | 'memberJoin'
  | 'memberLeave'
  | 'nameChange'
  | 'displayNameChange'
  | 'messageEdit'
  | 'messageDelete'
  | 'messageBulkDelete'
  | 'voiceJoin'
  | 'voiceMove'
  | 'voiceLeave'
  | 'avatarChange'
  | 'linkRedirect';

/** 文面で使える変数の名前（サーバーの TemplateVariable の name） */
export type TemplateVariableName =
  | 'server'
  | 'member_count'
  | 'date'
  | 'time'
  | 'user'
  | 'display_name'
  | 'user_id'
  | 'mention'
  | 'created'
  | 'account_age'
  | 'joined'
  | 'stay'
  | 'roles'
  | 'channel'
  | 'before'
  | 'after'
  | 'count'
  | 'logged_count'
  | 'level'
  | 'exp';

/**
 * channelId は、未選択か、チャンネルが削除されているか、本人へのDMなら null。
 * directMessage は memberJoin だけで true にできる
 */
export type CustomMessage = { event: CustomMessageEventName; channelId: string | null; directMessage: boolean; template: string };

/** pauseJoinsInRaid が true なら、レイドモード中は参加のメッセージを送らない */
export type CustomMessagesConfig = { messages: CustomMessage[]; pauseJoinsInRaid: boolean };

export type CustomMessageEventOption = {
  event: CustomMessageEventName;
  variables: TemplateVariableName[];
  /** メッセージを追加したときに入れておく文面（Botの言語） */
  initialTemplate: string;
};

/** 標準のログの、記録する内容の名前（サーバーの StandardLogGroup の key） */
export type StandardLogGroupName = 'messages' | 'members' | 'voice' | 'avatar';

/** 標準のログで、記録する内容ごとに追加するイベント。並びは追加する順で、画面のチェックボックスの並び */
export type StandardLogGroupOption = { group: StandardLogGroupName; events: CustomMessageEventName[] };

/** 新規メンバーの制限の名前（サーバーの NewMemberRestriction の key） */
export const NEW_MEMBER_RESTRICTIONS = ['messages', 'links', 'attachments', 'mentions'] as const;
export type NewMemberRestrictionName = (typeof NEW_MEMBER_RESTRICTIONS)[number];
/** 参加してから禁止する時間（分）。0 は無効 */
export type NewMemberRestrictions = Record<NewMemberRestrictionName, number>;

/** 認証ページに出す情報 */
export type VerificationInfo = {
  guildName: string;
  iconUrl: string | null;
  /** 認証の記録を残す日数 */
  retentionDays: number;
};

/** フォーラムに用意されたタグ */
export type ForumTag = { id: string; name: string };

/** 対応を管理できるフォーラム */
export type ForumOption = { id: string; name: string; tags: ForumTag[] };

export const BUTTON_STYLES = ['primary', 'success', 'secondary', 'danger'] as const;
export type ButtonStyle = (typeof BUTTON_STYLES)[number];

/** ステータスとして使うタグと、投稿に付ける操作ボタン。ボタンの文字にはタグの名前を使う */
export type ForumStatus = { tagId: string; buttonStyle: ButtonStyle; requiresReason: boolean; notifies: boolean; closes: boolean };

/** 投稿者への質問。options が空なら、文字の入力で回答してもらう。tagIds は、選択肢から、回答に選ばれたときに投稿に付けるタグの ID への対応 */
export type ForumQuestion = { label: string; options: string[]; tagIds: Record<string, string> };

/** フォーラム1つ分の対応管理。タグの ID は statuses に入っているもの。null なら、その場面では変更しない */
export type ForumSupport = {
  forumId: string;
  enabled: boolean;
  staffRoleIds: string[];
  notifyChannelId: string | null;
  /** 返信待ちの投稿の一覧を毎日送る時刻（0〜23時）。null は送らない。送るには notifyChannelId が必要 */
  digestHour: number | null;
  statuses: ForumStatus[];
  openedTagId: string | null;
  staffRepliedTagId: string | null;
  resolvedTagId: string | null;
  /** 発言が無い投稿を解決済みにするまでの日数。0 は無効 */
  inactiveDays: number;
  /** 解決済みの投稿に投稿者が発言したら、運営の返信後のステータスに戻す */
  reopens: boolean;
  /** 質問のメッセージの見出し。空なら標準の見出し */
  questionnaireTitle: string;
  questions: ForumQuestion[];
};

/** レベルに達したメンバーに付与するロール */
export type LevelReward = { level: number; roleId: string };

/** レベルの設定。必要なEXPは、レベル² × squareCoefficient + レベル × linearCoefficient */
export type Levels = {
  enabled: boolean;
  /** 一度数えてから、次のチャットを数えるまでの秒数。0なら、すべてのチャットを数える */
  cooldownSeconds: number;
  squareCoefficient: number;
  linearCoefficient: number;
  /** レベルアップの通知先。通知しないなら null */
  notifyChannelId: string | null;
  /** 通知の文面。空にして保存すると、標準の文面に戻る */
  message: string;
  rewards: LevelReward[];
  /** 上のレベルのロールを付与したら、それより下のレベルのロールを外すならtrue */
  removesPreviousRewards: boolean;
  excludedChannelIds: string[];
};

export type GuildConfig = {
  guild: GuildSummary;
  forums: ForumOption[];
  forumSupports: ForumSupport[];
  levels: Levels;
  /** レベルアップの通知の文面で使える変数 */
  levelMessageVariables: TemplateVariableName[];
  channels: ChannelOption[];
  roles: RoleOption[];
  general: GeneralConfig;
  automod: AutomodConfig;
  punishments: Punishment[];
  filters: FilterDefinition[];
  ignores: IgnoreConfig;
  inviteWhitelist: string[];
  /** ミュートロールが未設定のときに代わりに使われる「Muted」という名前のロール。無ければ null（タイムアウトを使う） */
  mutedRoleFallbackName: string | null;
  canResolveLinks: boolean;
  raidMode: boolean;
  spamRules: SpamRules;
  customMessages: CustomMessagesConfig;
  customMessageEvents: CustomMessageEventOption[];
  standardLogGroups: StandardLogGroupOption[];
  newMemberRestrictions: NewMemberRestrictions;
  recommended: RecommendedConfig;
};

export type ChannelExportStatus = 'QUEUED' | 'RUNNING' | 'COMPLETED' | 'FAILED';

export type ChannelExport = {
  id: string;
  channelId: string;
  channelName: string;
  includesThreads: boolean;
  status: ChannelExportStatus;
  requesterName: string;
  createdEpochSeconds: number;
  /** 自動で削除される時刻 */
  expiresEpochSeconds: number;
  channelsDone: number;
  /** 書き出すチャンネルの数。まだ調べていなければ 0 */
  channelsTotal: number;
  messageCount: number;
  sizeBytes: number;
  /** 上限を超えた、または取得に失敗したために保存しなかったファイルの数 */
  unsavedFiles: number;
};

export type ChannelExports = {
  /** このBotでエクスポートを使えるなら true */
  enabled: boolean;
  retentionDays: number;
  maxArchiveMegabytes: number;
  /** 1つのサーバーで保存しておけるエクスポートの数 */
  maxExports: number;
  /** ログイン中の利用者が開けるエクスポート */
  exports: ChannelExport[];
};

export type ChannelExportRequest = { channelId: string; includesThreads: boolean };
