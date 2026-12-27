import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { FieldErrors, UseFormRegister, UseFormSetValue } from 'react-hook-form'
import { Search, Trash2, UserCheck } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { FormField } from '@/components/forms/FormField'
import { normalizeTzPhone } from '@/core/utils/format'
import { useGuardianSearch } from '../hooks/useStudentQueries'
import { RELATIONSHIPS } from '../types'
import type { AdmissionValues } from '../validation/studentSchemas'

interface GuardianFieldsProps {
  index: number
  register: UseFormRegister<AdmissionValues>
  setValue: UseFormSetValue<AdmissionValues>
  errors?: FieldErrors<AdmissionValues['guardians'][number]>
  guardianId?: string
  phone: string
  onRemove?: () => void
  onMakePrimary: () => void
  primary: boolean
}

/**
 * One guardian of the admission form. Typing a phone number shows guardians who already exist with that number
 * (a sibling's parent), so the same person is linked instead of duplicated.
 */
export function GuardianFields({ index, register, setValue, errors, guardianId, phone, onRemove, onMakePrimary, primary }: GuardianFieldsProps) {
  const { t } = useTranslation()
  const normalized = normalizeTzPhone(phone ?? '')
  const matches = useGuardianSearch(normalized ?? '')
  const [dismissed, setDismissed] = useState<string | null>(null)
  const err = (m?: string) => (m ? t(m) : undefined)
  const prefix = `guardians.${index}` as const
  const suggestions = !guardianId && normalized && dismissed !== normalized ? matches.data?.content ?? [] : []

  return (
    <fieldset className="grid gap-3 rounded-lg border p-3">
      <legend className="px-1 text-sm font-medium">
        {t('students.guardian')} {index + 1}
        {guardianId && <span className="ml-2 text-xs text-success">· {t('students.existingGuardian')}</span>}
      </legend>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id={`g${index}Phone`} label={t('students.fields.phone')} error={err(errors?.phone?.message)}>
          <Input id={`g${index}Phone`} type="tel" inputMode="tel" placeholder="0754 123 456" {...register(`${prefix}.phone`, {
            onChange: () => guardianId && setValue(`${prefix}.guardianId`, undefined),
          })} />
        </FormField>
        <FormField id={`g${index}Rel`} label={t('students.fields.relationship')} error={err(errors?.relationship?.message)}>
          <Select id={`g${index}Rel`} {...register(`${prefix}.relationship`)}>
            {RELATIONSHIPS.map((r) => <option key={r} value={r}>{t(`students.relationship.${r}`)}</option>)}
          </Select>
        </FormField>
      </div>
      {suggestions.length > 0 && (
        <div className="grid gap-2 rounded-md bg-muted/50 p-2 text-sm">
          <p className="flex items-center gap-2 text-muted-foreground"><Search className="size-4" /> {t('students.guardianMatches')}</p>
          {suggestions.map((g) => (
            <div key={g.id} className="flex flex-wrap items-center justify-between gap-2">
              <span>{g.firstName} {g.lastName} · {g.phone} · {t('students.childrenCount', { count: g.studentCount })}</span>
              <Button type="button" size="sm" variant="outline" onClick={() => {
                setValue(`${prefix}.guardianId`, g.id)
                setValue(`${prefix}.firstName`, g.firstName, { shouldValidate: true })
                setValue(`${prefix}.lastName`, g.lastName, { shouldValidate: true })
                setValue(`${prefix}.email`, g.email ?? '')
                setValue(`${prefix}.occupation`, g.occupation ?? '')
              }}><UserCheck /> {t('students.useGuardian')}</Button>
            </div>
          ))}
          <Button type="button" size="sm" variant="ghost" className="justify-self-start" onClick={() => setDismissed(normalized)}>
            {t('students.newGuardianAnyway')}
          </Button>
        </div>
      )}
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id={`g${index}First`} label={t('students.fields.firstName')} error={err(errors?.firstName?.message)}>
          <Input id={`g${index}First`} disabled={Boolean(guardianId)} {...register(`${prefix}.firstName`)} />
        </FormField>
        <FormField id={`g${index}Last`} label={t('students.fields.lastName')} error={err(errors?.lastName?.message)}>
          <Input id={`g${index}Last`} disabled={Boolean(guardianId)} {...register(`${prefix}.lastName`)} />
        </FormField>
        <FormField id={`g${index}Email`} label={t('students.fields.email')} error={err(errors?.email?.message)}>
          <Input id={`g${index}Email`} type="email" disabled={Boolean(guardianId)} {...register(`${prefix}.email`)} />
        </FormField>
        <FormField id={`g${index}Job`} label={t('students.fields.occupation')}>
          <Input id={`g${index}Job`} disabled={Boolean(guardianId)} {...register(`${prefix}.occupation`)} />
        </FormField>
      </div>
      <div className="flex flex-wrap items-center gap-4 text-sm">
        <label className="flex items-center gap-2">
          <input type="radio" name="primaryGuardian" checked={primary} onChange={onMakePrimary} className="size-4 accent-primary" />
          {t('students.fields.primaryContact')}
        </label>
        <label className="flex items-center gap-2">
          <input type="checkbox" className="size-4 accent-primary" {...register(`${prefix}.feeResponsible`)} />
          {t('students.fields.feeResponsible')}
        </label>
        {onRemove && (
          <Button type="button" size="sm" variant="ghost" className="ml-auto text-destructive" onClick={onRemove}>
            <Trash2 /> {t('common.remove')}
          </Button>
        )}
      </div>
    </fieldset>
  )
}
