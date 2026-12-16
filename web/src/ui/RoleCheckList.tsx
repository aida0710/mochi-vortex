import type { RoleOption } from '../api/types';
import { toggled } from '../config/toggled';

type RoleCheckListProps = {
  roles: RoleOption[];
  selectedIds: string[];
  onChange: (selectedIds: string[]) => void;
  /** 選べる数の上限。達したら、選んでいないロールを選べなくする */
  max?: number;
};

/** ロールを複数選ぶチェックボックスの一覧 */
export function RoleCheckList({ roles, selectedIds, onChange, max = Infinity }: RoleCheckListProps) {
  return (
    <div className="check-list">
      {roles.map((role) => {
        const isSelected = selectedIds.includes(role.id);
        return (
          <label key={role.id}>
            <input
              type="checkbox"
              checked={isSelected}
              disabled={!isSelected && selectedIds.length >= max}
              onChange={(event) => onChange(toggled(selectedIds, role.id, event.target.checked))}
            />
            <span className="role-color" style={{ background: role.color ?? undefined }} />
            {role.name}
          </label>
        );
      })}
    </div>
  );
}
