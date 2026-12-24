import type { TemplateVariableName } from '../api/types';
import { useI18n } from '../i18n/I18nContext';
import { InsertSelect } from './InsertSelect';

type VariableSelectProps = { variables: TemplateVariableName[]; onInsert: (text: string) => void };

/** 文面に挿入する変数の選択欄 */
export function VariableSelect({ variables, onInsert }: VariableSelectProps) {
  const { t } = useI18n();
  const c = t.customMessages;
  return (
    <InsertSelect
      label={c.insertVariable}
      options={variables.map((name) => ({ text: `{${name}}`, label: `${c.variables[name]} {${name}}` }))}
      onInsert={onInsert}
    />
  );
}
