import type { CustomMessage, CustomMessageEventName, CustomMessageEventOption } from '../api/types';

/** 標準のログを、記録する内容ごとにまとめたもの。並びは画面のチェックボックスの並び */
export const STANDARD_LOG_GROUPS = {
  messages: ['messageEdit', 'messageDelete', 'messageBulkDelete', 'linkRedirect'],
  members: ['memberJoin', 'memberLeave', 'nameChange', 'displayNameChange'],
  voice: ['voiceJoin', 'voiceMove', 'voiceLeave'],
  avatar: ['avatarChange'],
} as const satisfies Record<string, readonly CustomMessageEventName[]>;

export type StandardLogGroupName = keyof typeof STANDARD_LOG_GROUPS;

export const STANDARD_LOG_GROUP_NAMES = Object.keys(STANDARD_LOG_GROUPS) as StandardLogGroupName[];

type StandardLogRequest = {
  groups: StandardLogGroupName[];
  channelId: string;
  /** いま登録されているメッセージ。同じイベントと送信先の組がすでにあれば、追加しない */
  existing: CustomMessage[];
  /** 文面は、各イベントの最初の文面（Botの言語）を使う */
  eventOptions: CustomMessageEventOption[];
};

/** @returns 選ばれた内容の標準のログのうち、まだ登録されていないもの */
export function buildStandardLogMessages({ groups, channelId, existing, eventOptions }: StandardLogRequest): CustomMessage[] {
  const isRegistered = (event: CustomMessageEventName) =>
    existing.some((message) => message.event === event && message.channelId === channelId && !message.directMessage);
  // 選んだ順ではなく、画面の並びの順に追加する
  return STANDARD_LOG_GROUP_NAMES.filter((group) => groups.includes(group))
    .flatMap((group) => STANDARD_LOG_GROUPS[group])
    .filter((event) => !isRegistered(event))
    .map((event) => ({
      event,
      channelId,
      directMessage: false,
      template: eventOptions.find((option) => option.event === event)!.initialTemplate,
    }));
}
