type InsertSelectProps = {
  /** 選ぶ前に表示する文（「変数を挿入」など） */
  label: string;
  /** text は挿入する文字列、label は一覧での表示 */
  options: { text: string; label: string }[];
  onInsert: (text: string) => void;
};

/** 選んだ文字列を入力欄へ挿入するための選択欄。選んだ後は元の表示に戻る */
export function InsertSelect({ label, options, onInsert }: InsertSelectProps) {
  return (
    <select aria-label={label} value="" onChange={(event) => onInsert(event.target.value)}>
      <option value="" disabled>
        {label}
      </option>
      {options.map((option) => (
        <option key={option.text} value={option.text}>
          {option.label}
        </option>
      ))}
    </select>
  );
}
