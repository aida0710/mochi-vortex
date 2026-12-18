import type {
  CustomMessage,
  CustomMessageEventName,
  CustomMessageEventOption,
  StandardLogGroupName,
  StandardLogGroupOption,
} from '../api/types';

type StandardLogRequest = {
  groups: StandardLogGroupName[];
  channelId: string;
  /** いま登録されているメッセージ。同じイベントと送信先の組がすでにあれば、追加しない */
  existing: CustomMessage[];
  /** 記録する内容ごとのイベント。Discordの /custommessage standardlogs と同じものを使うため、サーバーから受け取る */
  groupOptions: StandardLogGroupOption[];
  /** 文面は、各イベントの最初の文面（Botの言語）を使う */
  eventOptions: CustomMessageEventOption[];
};

/** @returns 選ばれた内容の標準のログのうち、まだ登録されていないもの */
export function buildStandardLogMessages({ groups, channelId, existing, groupOptions, eventOptions }: StandardLogRequest): CustomMessage[] {
  const isRegistered = (event: CustomMessageEventName) =>
    existing.some((message) => message.event === event && message.channelId === channelId && !message.directMessage);
  // 選んだ順ではなく、サーバーから受け取った並びの順に追加する
  return groupOptions
    .filter((option) => groups.includes(option.group))
    .flatMap((option) => option.events)
    .filter((event) => !isRegistered(event))
    .map((event) => ({
      event,
      channelId,
      directMessage: false,
      template: eventOptions.find((option) => option.event === event)!.initialTemplate,
    }));
}
