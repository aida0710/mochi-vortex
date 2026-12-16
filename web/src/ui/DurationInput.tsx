import { minutesToInput, parseMinutes } from '../config/duration';

type DurationInputProps = {
  /** 読み上げ用の名前 */
  label: string;
  /** 空欄（0分）のときに薄く出す文字 */
  emptyLabel: string;
  minutes: number;
  disabled?: boolean;
  onChange: (minutes: number) => void;
};

/** 期間の入力欄。読み取れた入力だけを親に渡す */
export function DurationInput({ label, emptyLabel, minutes, disabled = false, onChange }: DurationInputProps) {
  return (
    <input
      type="text"
      className="short"
      aria-label={label}
      placeholder={disabled ? '—' : emptyLabel}
      disabled={disabled}
      defaultValue={minutesToInput(minutes)}
      // 保存や「元に戻す」で値が外から変わったら、入力欄を作り直して表示を合わせる
      key={`${disabled}-${minutes}`}
      onBlur={(event) => {
        const parsed = parseMinutes(event.target.value);
        if (parsed === null) event.target.value = minutesToInput(minutes);
        else onChange(parsed);
      }}
    />
  );
}
