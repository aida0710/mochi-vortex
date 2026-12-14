import { saveSpamRules } from '../../api/client';
import { SPAM_RULES, type SpamRuleName, type SpamRuleSetting } from '../../api/types';
import { useGuildConfig } from '../../config/GuildConfigContext';
import { useDraft } from '../../config/useDraft';
import { Card } from '../../ui/Card';
import { NumberField } from '../../ui/NumberField';
import { PageHeader } from '../../ui/PageHeader';
import { SaveBar } from '../../ui/SaveBar';
import { SettingRow } from '../../ui/SettingRow';
import { useI18n } from '../../i18n/I18nContext';
import { NoPunishmentsCallout } from './NoPunishmentsCallout';

// サーバー側の範囲（AutomodManager.MAX_STRIKES）
const MAX_STRIKES = 100;
// スイッチをオンにしたときに入れるストライクの数
const DEFAULT_STRIKES = 1;

type LimitedRuleName = 'emojis' | 'caps' | 'attachments' | 'flood';

/** 上限を設定できるルールの、上限の範囲とオンにしたときの値（サーバーの SpamRule と同じ） */
const LIMITS: Record<LimitedRuleName, { min: number; max: number; initial: number }> = {
  emojis: { min: 3, max: 200, initial: 10 },
  caps: { min: 50, max: 100, initial: 70 },
  attachments: { min: 2, max: 50, initial: 5 },
  flood: { min: 3, max: 50, initial: 7 },
};

function hasLimit(rule: SpamRuleName): rule is LimitedRuleName {
  return rule in LIMITS;
}

export function SpamRulesPage() {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const s = t.spamRules;
  const draft = useDraft(config.spamRules, (spamRules) => saveSpamRules(config.guild.id, spamRules));
  const change = (rule: SpamRuleName, setting: SpamRuleSetting) => draft.setValue({ ...draft.value, [rule]: setting });

  return (
    <>
      <PageHeader title={s.title} lead={s.lead} />
      <NoPunishmentsCallout />
      <Card>
        {SPAM_RULES.map((rule) => {
          const setting = draft.value[rule];
          const enabled = setting.strikes > 0;
          const initialLimit = hasLimit(rule) ? LIMITS[rule].initial : 0;
          return (
            <SettingRow
              key={rule}
              label={s[rule]}
              hint={s[`${rule}Hint`]}
              toggle={{
                checked: enabled,
                onChange: (on) => change(rule, on ? { limit: initialLimit, strikes: DEFAULT_STRIKES } : { limit: 0, strikes: 0 }),
              }}
            >
              {enabled && (
                <>
                  {hasLimit(rule) && (
                    <NumberField
                      label={s.limitOf(s[rule])}
                      suffix={s[`${rule}Unit`]}
                      value={setting.limit}
                      min={LIMITS[rule].min}
                      max={LIMITS[rule].max}
                      onChange={(limit) => change(rule, { ...setting, limit })}
                    />
                  )}
                  <NumberField
                    label={t.automod.strikesOf(s[rule])}
                    suffix={t.common.strikes}
                    value={setting.strikes}
                    min={1}
                    max={MAX_STRIKES}
                    onChange={(strikes) => change(rule, { ...setting, strikes })}
                  />
                </>
              )}
            </SettingRow>
          );
        })}
      </Card>
      <SaveBar draft={draft} />
    </>
  );
}
