import { saveAutomod } from '../../api/client';
import type { AutomodConfig } from '../../api/types';
import { useGuildConfig } from '../../config/GuildConfigContext';
import { useDraft } from '../../config/useDraft';
import { Card } from '../../ui/Card';
import { NumberField } from '../../ui/NumberField';
import { PageHeader } from '../../ui/PageHeader';
import { SaveBar } from '../../ui/SaveBar';
import { SettingRow } from '../../ui/SettingRow';
import { useI18n } from '../../i18n/I18nContext';
import { NoPunishmentsCallout } from './NoPunishmentsCallout';

// サーバー側の範囲（AutomodManager、GuildConfigService）
const MAX_STRIKES = 100;
const MAX_LINES_LIMIT = 4000;
const MENTION_MINIMUM = 4;
const ROLE_MENTION_MINIMUM = 2;
const MAX_MENTIONS = 32767;
const MAX_DUPLICATE_THRESHOLD = 100;
const MIN_RAID_JOINS = 2;
const MAX_RAID_JOINS = 1000;
const MIN_RAID_SECONDS = 2;
const MAX_RAID_SECONDS = 3600;
// 名前の先頭にあると直す対象になる記号（OtherUtil.DEHOIST_ORIGINAL）。後ろの文字ほど対象が広い
const DEHOIST_CHARACTERS = ['!', '"', '#', '$', '%', '&', "'", '(', ')', '*', '+', ',', '-', '.', '/'];

// スイッチをオンにしたときに入れる値（サーバーの RecommendedSettings と同じ。@everyone は推奨に含まれないので画面だけの値）
const DEFAULTS = {
  inviteStrikes: 2,
  referralStrikes: 3,
  copypastaStrikes: 1,
  everyoneStrikes: 1,
  maxLines: 10,
  maxMentions: 10,
  maxRoleMentions: 4,
  duplicateStrikes: 1,
  duplicateDeleteThreshold: 2,
  duplicateStrikeThreshold: 4,
  raidJoins: 10,
  raidSeconds: 10,
  dehoistCharacter: '!',
};

type StrikeKey = 'inviteStrikes' | 'referralStrikes' | 'copypastaStrikes' | 'everyoneStrikes';

export function AutomodPage() {
  const { config } = useGuildConfig();
  const { t } = useI18n();
  const a = t.automod;
  const draft = useDraft(config.automod, (automod) => saveAutomod(config.guild.id, automod));
  const automod = draft.value;
  const change = (changed: Partial<AutomodConfig>) => draft.setValue({ ...automod, ...changed });

  const strikeRow = (key: StrikeKey, label: string, hint?: string) => {
    const enabled = automod[key] > 0;
    return (
      <SettingRow label={label} hint={hint} toggle={{ checked: enabled, onChange: (on) => change({ [key]: on ? DEFAULTS[key] : 0 }) }}>
        {enabled && (
          <NumberField
            label={a.strikesOf(label)}
            suffix={t.common.strikes}
            value={automod[key]}
            min={1}
            max={MAX_STRIKES}
            onChange={(strikes) => change({ [key]: strikes })}
          />
        )}
      </SettingRow>
    );
  };

  const duplicatesOn = automod.duplicateStrikes > 0;
  const maxLinesOn = automod.maxLines > 0;
  const mentionsOn = automod.maxMentions > 0 || automod.maxRoleMentions > 0;
  const raidOn = automod.raidJoins > 0;
  const dehoistOn = automod.dehoistCharacter !== '';

  return (
    <>
      <PageHeader title={a.title} lead={a.lead} />
      <NoPunishmentsCallout />
      <Card title={a.links}>
        {strikeRow('inviteStrikes', a.invites, a.invitesHint)}
        {strikeRow('referralStrikes', a.referrals)}
        {config.canResolveLinks && (
          <SettingRow
            label={a.resolveLinks}
            hint={a.resolveLinksHint}
            toggle={{ checked: automod.resolveLinks, onChange: (resolveLinks) => change({ resolveLinks }) }}
          />
        )}
      </Card>
      <Card title={a.spam}>
        <SettingRow
          label={a.duplicates}
          hint={a.duplicatesHint}
          toggle={{
            checked: duplicatesOn,
            onChange: (on) =>
              change(
                on
                  ? {
                      duplicateStrikes: DEFAULTS.duplicateStrikes,
                      duplicateDeleteThreshold: DEFAULTS.duplicateDeleteThreshold,
                      duplicateStrikeThreshold: DEFAULTS.duplicateStrikeThreshold,
                    }
                  : { duplicateStrikes: 0, duplicateDeleteThreshold: 0, duplicateStrikeThreshold: 0 },
              ),
          }}
        >
          {duplicatesOn && (
            <>
              <NumberField
                label={a.duplicateDeleteThreshold}
                suffix={a.duplicateDeleteSuffix}
                value={automod.duplicateDeleteThreshold}
                min={1}
                max={MAX_DUPLICATE_THRESHOLD}
                onChange={(duplicateDeleteThreshold) => change({ duplicateDeleteThreshold })}
              />
              {/* 「4回目から1ストライク」と続けて読むので、幅が足りる限り同じ行に置く */}
              <span className="joined-fields">
                <NumberField
                  label={a.duplicateStrikeThreshold}
                  suffix={a.duplicateStrikeSuffix}
                  value={automod.duplicateStrikeThreshold}
                  min={1}
                  max={MAX_DUPLICATE_THRESHOLD}
                  onChange={(duplicateStrikeThreshold) => change({ duplicateStrikeThreshold })}
                />
                <NumberField
                  label={a.duplicateStrikes}
                  suffix={t.common.strikes}
                  value={automod.duplicateStrikes}
                  min={1}
                  max={MAX_STRIKES}
                  onChange={(duplicateStrikes) => change({ duplicateStrikes })}
                />
              </span>
            </>
          )}
        </SettingRow>
        <SettingRow
          label={a.maxLines}
          hint={a.maxLinesHint}
          toggle={{ checked: maxLinesOn, onChange: (on) => change({ maxLines: on ? DEFAULTS.maxLines : 0 }) }}
        >
          {maxLinesOn && (
            <NumberField
              label={a.maxLines}
              suffix={a.lines}
              value={automod.maxLines}
              min={1}
              max={MAX_LINES_LIMIT}
              onChange={(maxLines) => change({ maxLines })}
            />
          )}
        </SettingRow>
        <SettingRow
          label={a.maxMentions}
          hint={a.maxMentionsHint}
          toggle={{
            checked: mentionsOn,
            onChange: (on) =>
              change(on ? { maxMentions: DEFAULTS.maxMentions, maxRoleMentions: DEFAULTS.maxRoleMentions } : { maxMentions: 0, maxRoleMentions: 0 }),
          }}
        >
          {mentionsOn && (
            <>
              <NumberField
                label={a.maxUserMentions}
                prefix={a.users}
                value={automod.maxMentions}
                min={MENTION_MINIMUM}
                max={MAX_MENTIONS}
                onChange={(maxMentions) => change({ maxMentions })}
              />
              <NumberField
                label={a.maxRoleMentions}
                prefix={a.roles}
                value={automod.maxRoleMentions}
                min={ROLE_MENTION_MINIMUM}
                max={MAX_MENTIONS}
                onChange={(maxRoleMentions) => change({ maxRoleMentions })}
              />
            </>
          )}
        </SettingRow>
        {strikeRow('everyoneStrikes', a.everyone, a.everyoneHint)}
        {strikeRow('copypastaStrikes', a.copypastas)}
      </Card>
      <Card title={a.joinsAndNames}>
        <SettingRow
          label={a.autoRaid}
          hint={a.autoRaidHint}
          toggle={{
            checked: raidOn,
            onChange: (on) => change(on ? { raidJoins: DEFAULTS.raidJoins, raidSeconds: DEFAULTS.raidSeconds } : { raidJoins: 0, raidSeconds: 0 }),
          }}
        >
          {raidOn && (
            <span className="joined-fields">
              <NumberField
                label={a.raidJoins}
                suffix={a.raidJoinsSuffix}
                value={automod.raidJoins}
                min={MIN_RAID_JOINS}
                max={MAX_RAID_JOINS}
                onChange={(raidJoins) => change({ raidJoins })}
              />
              <NumberField
                label={a.raidSeconds}
                suffix={a.raidSecondsSuffix}
                value={automod.raidSeconds}
                min={MIN_RAID_SECONDS}
                max={MAX_RAID_SECONDS}
                onChange={(raidSeconds) => change({ raidSeconds })}
              />
            </span>
          )}
        </SettingRow>
        <SettingRow
          label={a.dehoist}
          hint={a.dehoistHint}
          toggle={{ checked: dehoistOn, onChange: (on) => change({ dehoistCharacter: on ? DEFAULTS.dehoistCharacter : '' }) }}
        >
          {dehoistOn && (
            <select
              className="symbol-select"
              aria-label={a.dehoistCharacter}
              value={automod.dehoistCharacter}
              onChange={(event) => change({ dehoistCharacter: event.target.value })}
            >
              {DEHOIST_CHARACTERS.map((character) => (
                <option key={character} value={character}>
                  {character}
                </option>
              ))}
            </select>
          )}
        </SettingRow>
      </Card>
      <SaveBar draft={draft} />
    </>
  );
}
