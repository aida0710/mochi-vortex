import type { Levels } from '../../api/types';
import { useI18n } from '../../i18n/I18nContext';
import { NumberField } from '../../ui/NumberField';
import type { LevelSectionProps } from './LevelsPage';

// サーバー側の上限（LevelFormula.MAX_COEFFICIENT）
const MAX_COEFFICIENT = 10_000;
// 計算式の結果の例として、必要なEXPを表示するレベル。/levels show と同じ
const EXAMPLE_LEVELS = [1, 5, 10, 20, 50];

/** サーバーの LevelFormula.requiredExp と同じ計算 */
function requiredExp({ squareCoefficient, linearCoefficient }: Levels, level: number): number {
  return squareCoefficient * level * level + linearCoefficient * level;
}

/** レベルに必要なEXPの計算式と、その結果の例 */
export function LevelFormulaFields({ levels, onChange }: LevelSectionProps) {
  const { t } = useI18n();
  const l = t.levels;
  return (
    <>
      <div className="level-formula">
        <span>{l.requiredExp} =</span>
        <NumberField
          label={l.squareCoefficient}
          suffix={`× ${l.level}² +`}
          value={levels.squareCoefficient}
          min={0}
          max={MAX_COEFFICIENT}
          onChange={(squareCoefficient) => onChange({ ...levels, squareCoefficient })}
        />
        <NumberField
          label={l.linearCoefficient}
          suffix={`× ${l.level}`}
          value={levels.linearCoefficient}
          min={0}
          max={MAX_COEFFICIENT}
          onChange={(linearCoefficient) => onChange({ ...levels, linearCoefficient })}
        />
      </div>
      <div className="setting-hint">{l.formulaHint}</div>
      <dl className="flow-branches level-examples">
        {EXAMPLE_LEVELS.map((level) => (
          <div key={level}>
            <dt>{l.levelName(level)}</dt>
            <dd>{l.exp(requiredExp(levels, level))}</dd>
          </div>
        ))}
      </dl>
    </>
  );
}
