import { useTranslation } from 'react-i18next'
import { Checkbox } from '@/components/ui/checkbox'
import type { Role } from '../types'

interface RoleChecklistProps {
  roles: Role[]
  value: string[]
  onChange: (value: string[]) => void
}

export function RoleChecklist({ roles, value, onChange }: RoleChecklistProps) {
  const { t } = useTranslation()
  return (
    <fieldset className="grid gap-2">
      <legend className="mb-1 text-sm font-medium">{t('users.fields.roles')}</legend>
      <div className="grid gap-2 sm:grid-cols-2">
        {roles.map((role) => (
          <label key={role.id} className="flex items-start gap-2 rounded-md border p-2 text-sm">
            <Checkbox
              className="mt-0.5"
              checked={value.includes(role.id)}
              onChange={() => onChange(value.includes(role.id) ? value.filter((id) => id !== role.id) : [...value, role.id])}
            />
            <span>
              <span className="block font-medium">{role.name}</span>
              {role.description && <span className="block text-xs text-muted-foreground">{role.description}</span>}
            </span>
          </label>
        ))}
      </div>
    </fieldset>
  )
}
