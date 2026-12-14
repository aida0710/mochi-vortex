import type { ReactNode } from 'react';
import { Switch } from './Switch';

type SettingRowProps = {
  label: string;
  hint?: string;
  /** 設定の有効・無効を切り替えるスイッチ */
  toggle?: { checked: boolean; onChange: (checked: boolean) => void };
  /** 入力欄 */
  children?: ReactNode;
};

/** 設定1項目の行。広い画面では名前・入力欄・スイッチを横に並べ、狭い画面では入力欄を次の段に出す */
export function SettingRow({ label, hint, toggle, children }: SettingRowProps) {
  return (
    <div className="setting-row">
      <div className="setting-text">
        <div className="setting-label">{label}</div>
        {hint && <div className="setting-hint">{hint}</div>}
      </div>
      {children && <div className="setting-controls">{children}</div>}
      {toggle && <Switch label={label} checked={toggle.checked} onChange={toggle.onChange} />}
    </div>
  );
}
