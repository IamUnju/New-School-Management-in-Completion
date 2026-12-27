import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Button } from '@/components/ui/button'
import { Card, CardContent } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { Skeleton } from '@/components/ui/skeleton'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { schoolApi } from '../api/schoolApi'
import { schoolKeys, useSchoolMutation, useSettings } from '../hooks/useSchoolQueries'
import type { Setting } from '../types'

export function SettingsTab() {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const editable = can(Permissions.SCHOOL_MANAGE)
  const settings = useSettings()
  const save = useSchoolMutation(schoolApi.saveSettings, (s) => [schoolKeys.settings(s)])
  /** Only the user's unsaved edits are local state; everything else comes from the server. */
  const [edits, setEdits] = useState<Record<string, string>>({})

  if (settings.isLoading) return <Skeleton className="h-48 w-full" />

  const draft: Setting[] = (settings.data ?? []).map((setting) =>
    setting.key in edits ? { ...setting, value: edits[setting.key] } : setting)
  const update = (key: string, value: string) => setEdits((current) => ({ ...current, [key]: value }))

  return (
    <Card>
      <CardContent className="grid gap-4 pt-5">
        {draft.map((setting) => (
          <div key={setting.key} className="grid gap-1 sm:grid-cols-[16rem_1fr] sm:items-center">
            <label htmlFor={`setting-${setting.key}`} className="text-sm">
              <span className="font-medium">{t(`school.settingLabels.${setting.key.replaceAll('.', '_')}`, { defaultValue: setting.key })}</span>
              <span className="block font-mono text-xs text-muted-foreground">{setting.key}</span>
            </label>
            {setting.dataType === 'BOOLEAN' ? (
              <Select id={`setting-${setting.key}`} disabled={!editable} value={setting.value ?? 'false'} onChange={(e) => update(setting.key, e.target.value)}>
                <option value="true">{t('common.yes')}</option>
                <option value="false">{t('common.no')}</option>
              </Select>
            ) : (
              <Input
                id={`setting-${setting.key}`}
                disabled={!editable}
                type={setting.dataType === 'NUMBER' ? 'number' : setting.dataType === 'DATE' ? 'date' : 'text'}
                value={setting.value ?? ''}
                onChange={(e) => update(setting.key, e.target.value)}
              />
            )}
          </div>
        ))}
        {editable && (
          <div>
            <Button disabled={save.isPending || Object.keys(edits).length === 0}
                    onClick={() => save.mutate(draft, { onSuccess: () => setEdits({}) })}>{t('common.save')}</Button>
          </div>
        )}
      </CardContent>
    </Card>
  )
}
