import { useMemo } from 'react'
import { Controller, useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useTranslation } from 'react-i18next'
import { Checkbox } from '@/components/ui/checkbox'
import { Input } from '@/components/ui/input'
import { Textarea } from '@/components/ui/textarea'
import { FormField } from '@/components/forms/FormField'
import { FormDialog } from '@/components/forms/FormDialog'
import { problemMessage } from '@/core/api/axiosClient'
import { usersApi } from '../api/authApi'
import { usePermissionCatalogue } from '../hooks/useUserQueries'
import { useIdentityMutation } from '../hooks/useIdentityMutation'
import { roleSchema, type RoleValues } from '../validation/userSchemas'
import type { PermissionInfo, Role } from '../types'

/** Platform permissions are never shown: they cannot be granted to school roles. */
const HIDDEN_MODULES = new Set(['platform'])

export function RoleDialog({ role, onClose }: { role?: Role; onClose: () => void }) {
  const { t } = useTranslation()
  const catalogue = usePermissionCatalogue()
  const save = useIdentityMutation((values: RoleValues) => (role ? usersApi.updateRole(role.id, values) : usersApi.createRole(values)))
  const form = useForm<RoleValues>({
    resolver: zodResolver(roleSchema),
    defaultValues: { name: role?.name ?? '', description: role?.description ?? '', permissionCodes: role?.permissionCodes ?? [] },
  })
  const { errors } = form.formState
  const grouped = useMemo(() => {
    const groups = new Map<string, PermissionInfo[]>()
    for (const permission of catalogue.data ?? []) {
      if (HIDDEN_MODULES.has(permission.moduleName)) continue
      groups.set(permission.moduleName, [...(groups.get(permission.moduleName) ?? []), permission])
    }
    return [...groups.entries()]
  }, [catalogue.data])

  return (
    <FormDialog
      open
      wide
      onOpenChange={(open) => !open && onClose()}
      title={role ? t('roles.edit', { name: role.name }) : t('roles.create')}
      description={t('roles.hint')}
      pending={save.isPending}
      error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
      onSubmit={form.handleSubmit(async (values) => {
        await save.mutateAsync(values)
        onClose()
      })}
    >
      <FormField id="roleName" label={t('roles.name')} error={errors.name && t(errors.name.message ?? '')}>
        <Input id="roleName" {...form.register('name')} />
      </FormField>
      <FormField id="roleDescription" label={t('roles.description')}>
        <Textarea id="roleDescription" rows={2} {...form.register('description')} />
      </FormField>
      <Controller
        control={form.control}
        name="permissionCodes"
        render={({ field }) => (
          <div className="grid gap-4">
            {grouped.map(([moduleName, permissions]) => {
              const codes = permissions.map((p) => p.code)
              const allChecked = codes.every((code) => field.value.includes(code))
              return (
                <fieldset key={moduleName} className="grid gap-2 rounded-lg border p-3">
                  <legend className="px-1 text-sm font-semibold">
                    <label className="flex items-center gap-2">
                      <Checkbox
                        checked={allChecked}
                        onChange={() => field.onChange(allChecked
                          ? field.value.filter((code) => !codes.includes(code))
                          : [...new Set([...field.value, ...codes])])}
                      />
                      {t(`roles.modules.${moduleName}`, { defaultValue: moduleName })}
                    </label>
                  </legend>
                  <div className="grid gap-1 sm:grid-cols-2">
                    {permissions.map((permission) => (
                      <label key={permission.code} className="flex items-start gap-2 text-sm">
                        <Checkbox
                          className="mt-0.5"
                          checked={field.value.includes(permission.code)}
                          onChange={() => field.onChange(field.value.includes(permission.code)
                            ? field.value.filter((code) => code !== permission.code)
                            : [...field.value, permission.code])}
                        />
                        <span>
                          <span className="block">{permission.description ?? permission.code}</span>
                          <span className="block font-mono text-[11px] text-muted-foreground">{permission.code}</span>
                        </span>
                      </label>
                    ))}
                  </div>
                </fieldset>
              )
            })}
          </div>
        )}
      />
    </FormDialog>
  )
}
