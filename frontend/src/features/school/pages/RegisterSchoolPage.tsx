import { useState } from 'react'
import { useFieldArray, useForm, useWatch, type FieldPath } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { useQueryClient } from '@tanstack/react-query'
import { Check, ChevronLeft, ChevronRight } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Checkbox } from '@/components/ui/checkbox'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { FormField } from '@/components/forms/FormField'
import { PageHeader } from '@/components/forms/PageHeader'
import { problemMessage } from '@/core/api/axiosClient'
import { normalizeTzPhone } from '@/core/utils/format'
import { useDocumentTitle } from '@/core/hooks/useDocumentTitle'
import { toast } from '@/core/hooks/useToast'
import { cn } from '@/core/utils/cn'
import { platformApi } from '../api/schoolApi'
import { onboardingSchema, type OnboardingValues } from '../validation/schoolSchemas'
import { EDUCATION_LEVEL_CODES, SCHOOL_TYPES, type OnboardSchoolInput } from '../types'

const STEPS = ['school', 'levels', 'calendar', 'administrator', 'review'] as const

const STEP_FIELDS: Record<(typeof STEPS)[number], FieldPath<OnboardingValues>[]> = {
  school: ['schoolCode', 'school', 'currencyCode'],
  levels: ['educationLevels', 'streams'],
  calendar: ['academicYear', 'terms'],
  administrator: ['administrator'],
  review: [],
}

function defaultCalendar(year: number) {
  return {
    academicYear: { name: String(year), startDate: `${year}-01-08`, endDate: `${year}-12-05` },
    terms: [
      { name: 'Term 1', termNumber: 1, startDate: `${year}-01-08`, endDate: `${year}-06-06` },
      { name: 'Term 2', termNumber: 2, startDate: `${year}-07-07`, endDate: `${year}-12-05` },
    ],
  }
}

/** Setup wizard for a new school with Tanzanian defaults (Baby Class to Form 6). */
export default function RegisterSchoolPage() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [step, setStep] = useState(0)
  const [submitError, setSubmitError] = useState<string | null>(null)
  useDocumentTitle(t('platform.register'))

  const year = new Date().getFullYear() + (new Date().getMonth() >= 9 ? 1 : 0)
  const form = useForm<OnboardingValues>({
    resolver: zodResolver(onboardingSchema),
    mode: 'onTouched',
    defaultValues: {
      schoolCode: '',
      school: { name: '', schoolType: 'PRIVATE', registrationNumber: '', email: '', phone: '', address: '' },
      currencyCode: 'TZS',
      educationLevels: ['PRE_PRIMARY', 'PRIMARY'],
      streams: 'A',
      includeCalendar: true,
      ...defaultCalendar(year),
      administrator: { username: '', email: '', phone: '', firstName: '', lastName: '', password: '', confirmPassword: '' },
    },
  })
  const terms = useFieldArray({ control: form.control, name: 'terms' })
  const { errors, isSubmitting } = form.formState
  const values = useWatch({ control: form.control }) as OnboardingValues
  const err = (message?: string) => (message ? t(message) : undefined)

  const next = async () => {
    const current = STEPS[step]
    const valid = await form.trigger(STEP_FIELDS[current])
    if (!valid) return
    if (current === 'school') {
      const { available } = await platformApi.codeAvailable(values.schoolCode).catch(() => ({ available: true }))
      if (!available) {
        form.setError('schoolCode', { message: 'validation.schoolCodeTaken' })
        return
      }
    }
    setStep((s) => Math.min(s + 1, STEPS.length - 1))
  }

  const submit = form.handleSubmit(async (v) => {
    setSubmitError(null)
    const body: OnboardSchoolInput = {
      schoolCode: v.schoolCode.toUpperCase(),
      school: { ...v.school, phone: v.school.phone ? (normalizeTzPhone(v.school.phone) ?? undefined) : undefined, email: v.school.email || undefined },
      currencyCode: v.currencyCode.toUpperCase(),
      educationLevels: v.educationLevels,
      streams: v.streams.split(',').map((s) => s.trim()).filter(Boolean),
      academicYear: v.includeCalendar ? v.academicYear : undefined,
      terms: v.includeCalendar ? v.terms : [],
      administrator: {
        username: v.administrator.username,
        email: v.administrator.email || undefined,
        phone: v.administrator.phone || undefined,
        firstName: v.administrator.firstName,
        lastName: v.administrator.lastName,
        password: v.administrator.password,
      },
    }
    try {
      const result = await platformApi.onboard(body)
      await queryClient.invalidateQueries({ queryKey: ['platform', 'schools'] })
      toast.success(t('wizard.done', { name: result.school.name, username: result.administratorUsername }))
      navigate('/platform/schools')
    } catch (error) {
      setSubmitError(problemMessage(error, t('common.failed')))
    }
  })

  const toggleLevel = (code: (typeof EDUCATION_LEVEL_CODES)[number]) => {
    const current = form.getValues('educationLevels')
    form.setValue('educationLevels', current.includes(code) ? current.filter((c) => c !== code) : [...current, code], { shouldValidate: true })
  }

  return (
    <div className="mx-auto grid max-w-3xl gap-6">
      <PageHeader title={t('platform.register')} description={t('wizard.intro')} />

      <ol className="flex flex-wrap gap-2 text-sm">
        {STEPS.map((name, index) => (
          <li key={name} className={cn('flex items-center gap-2 rounded-full border px-3 py-1', index === step && 'border-primary bg-primary/10 font-medium', index < step && 'text-muted-foreground')}>
            <span className={cn('flex size-5 items-center justify-center rounded-full bg-muted text-xs', index < step && 'bg-success text-white')}>
              {index < step ? <Check className="size-3" /> : index + 1}
            </span>
            {t(`wizard.steps.${name}`)}
          </li>
        ))}
      </ol>

      <form onSubmit={(e) => { e.preventDefault(); if (STEPS[step] === 'review') void submit(); else void next() }} noValidate>
        <Card>
          <CardHeader>
            <CardTitle>{t(`wizard.steps.${STEPS[step]}`)}</CardTitle>
            <CardDescription>{t(`wizard.hints.${STEPS[step]}`)}</CardDescription>
          </CardHeader>
          <CardContent className="grid gap-4">
            {STEPS[step] === 'school' && (
              <div className="grid gap-4 md:grid-cols-2">
                <FormField id="schoolName" label={t('school.fields.name')} error={err(errors.school?.name?.message)} className="md:col-span-2">
                  <Input id="schoolName" {...form.register('school.name')} />
                </FormField>
                <FormField id="schoolCode" label={t('wizard.schoolCode')} hint={t('wizard.schoolCodeHint')} error={err(errors.schoolCode?.message)}>
                  <Input id="schoolCode" className="uppercase" maxLength={20} {...form.register('schoolCode')} />
                </FormField>
                <FormField id="wizardType" label={t('school.fields.type')}>
                  <Select id="wizardType" {...form.register('school.schoolType')}>
                    {SCHOOL_TYPES.map((type) => <option key={type} value={type}>{t(`school.types.${type}`)}</option>)}
                  </Select>
                </FormField>
                <FormField id="wizardReg" label={t('school.fields.registrationNumber')}>
                  <Input id="wizardReg" {...form.register('school.registrationNumber')} />
                </FormField>
                <FormField id="wizardCurrency" label={t('wizard.currency')} error={err(errors.currencyCode?.message)}>
                  <Input id="wizardCurrency" className="uppercase" maxLength={3} {...form.register('currencyCode')} />
                </FormField>
                <FormField id="wizardEmail" label={t('school.fields.email')} error={err(errors.school?.email?.message)}>
                  <Input id="wizardEmail" type="email" {...form.register('school.email')} />
                </FormField>
                <FormField id="wizardPhone" label={t('school.fields.phone')} error={err(errors.school?.phone?.message)}>
                  <Input id="wizardPhone" type="tel" {...form.register('school.phone')} />
                </FormField>
                <FormField id="wizardAddress" label={t('school.fields.address')} className="md:col-span-2">
                  <Textarea id="wizardAddress" {...form.register('school.address')} />
                </FormField>
              </div>
            )}

            {STEPS[step] === 'levels' && (
              <>
                <fieldset className="grid gap-2">
                  <legend className="mb-2 text-sm font-medium">{t('wizard.levelsOffered')}</legend>
                  {EDUCATION_LEVEL_CODES.map((code) => (
                    <label key={code} className="flex items-start gap-3 rounded-lg border p-3">
                      <Checkbox className="mt-0.5" checked={values.educationLevels.includes(code)} onChange={() => toggleLevel(code)} />
                      <span>
                        <span className="block font-medium">{t(`wizard.levels.${code}.name`)}</span>
                        <span className="block text-sm text-muted-foreground">{t(`wizard.levels.${code}.grades`)}</span>
                      </span>
                    </label>
                  ))}
                  {errors.educationLevels && <p className="text-sm text-destructive">{err(errors.educationLevels.message)}</p>}
                </fieldset>
                <FormField id="wizardStreams" label={t('wizard.streams')} hint={t('wizard.streamsHint')}>
                  <Input id="wizardStreams" {...form.register('streams')} />
                </FormField>
              </>
            )}

            {STEPS[step] === 'calendar' && (
              <>
                <label className="flex items-center gap-2 text-sm">
                  <Checkbox {...form.register('includeCalendar')} /> {t('wizard.includeCalendar')}
                </label>
                {values.includeCalendar && (
                  <>
                    <div className="grid gap-3 sm:grid-cols-3">
                      <FormField id="wizYear" label={t('school.calendar.yearName')}>
                        <Input id="wizYear" {...form.register('academicYear.name')} />
                      </FormField>
                      <FormField id="wizYearStart" label={t('school.calendar.startDate')}>
                        <Input id="wizYearStart" type="date" {...form.register('academicYear.startDate')} />
                      </FormField>
                      <FormField id="wizYearEnd" label={t('school.calendar.endDate')} error={err(errors.academicYear?.endDate?.message)}>
                        <Input id="wizYearEnd" type="date" {...form.register('academicYear.endDate')} />
                      </FormField>
                    </div>
                    <div className="grid gap-2">
                      <p className="text-sm font-medium">{t('wizard.terms')}</p>
                      {terms.fields.map((field, index) => (
                        <div key={field.id} className="grid gap-2 rounded-lg border p-3 sm:grid-cols-[1fr_9rem_9rem_auto] sm:items-end">
                          <FormField id={`term-${index}-name`} label={t('school.calendar.termName')}>
                            <Input id={`term-${index}-name`} {...form.register(`terms.${index}.name`)} />
                          </FormField>
                          <FormField id={`term-${index}-start`} label={t('school.calendar.startDate')}>
                            <Input id={`term-${index}-start`} type="date" {...form.register(`terms.${index}.startDate`)} />
                          </FormField>
                          <FormField id={`term-${index}-end`} label={t('school.calendar.endDate')}>
                            <Input id={`term-${index}-end`} type="date" {...form.register(`terms.${index}.endDate`)} />
                          </FormField>
                          <Button type="button" variant="ghost" onClick={() => terms.remove(index)}>{t('common.remove')}</Button>
                        </div>
                      ))}
                      {terms.fields.length < 4 && (
                        <div>
                          <Button type="button" variant="outline" size="sm" onClick={() => terms.append({
                            name: `Term ${terms.fields.length + 1}`, termNumber: terms.fields.length + 1,
                            startDate: values.academicYear.startDate, endDate: values.academicYear.endDate,
                          })}>
                            {t('school.calendar.addTerm')}
                          </Button>
                        </div>
                      )}
                    </div>
                  </>
                )}
              </>
            )}

            {STEPS[step] === 'administrator' && (
              <div className="grid gap-4 md:grid-cols-2">
                <FormField id="admFirst" label={t('users.fields.firstName')} error={err(errors.administrator?.firstName?.message)}>
                  <Input id="admFirst" {...form.register('administrator.firstName')} />
                </FormField>
                <FormField id="admLast" label={t('users.fields.lastName')} error={err(errors.administrator?.lastName?.message)}>
                  <Input id="admLast" {...form.register('administrator.lastName')} />
                </FormField>
                <FormField id="admUser" label={t('users.fields.username')} hint={t('users.usernameHint')} error={err(errors.administrator?.username?.message)}>
                  <Input id="admUser" autoComplete="off" {...form.register('administrator.username')} />
                </FormField>
                <FormField id="admPhone" label={t('users.fields.phone')} error={err(errors.administrator?.phone?.message)}>
                  <Input id="admPhone" type="tel" {...form.register('administrator.phone')} />
                </FormField>
                <FormField id="admEmail" label={t('users.fields.email')} error={err(errors.administrator?.email?.message)} className="md:col-span-2">
                  <Input id="admEmail" type="email" {...form.register('administrator.email')} />
                </FormField>
                <FormField id="admPass" label={t('users.fields.password')} hint={t('users.passwordHint')} error={err(errors.administrator?.password?.message)}>
                  <Input id="admPass" type="password" autoComplete="new-password" {...form.register('administrator.password')} />
                </FormField>
                <FormField id="admConfirm" label={t('users.fields.confirmPassword')} error={err(errors.administrator?.confirmPassword?.message)}>
                  <Input id="admConfirm" type="password" autoComplete="new-password" {...form.register('administrator.confirmPassword')} />
                </FormField>
              </div>
            )}

            {STEPS[step] === 'review' && (
              <dl className="grid gap-3 text-sm sm:grid-cols-[12rem_1fr]">
                <dt className="text-muted-foreground">{t('school.fields.name')}</dt>
                <dd className="font-medium">{values.school.name} ({values.schoolCode.toUpperCase()})</dd>
                <dt className="text-muted-foreground">{t('wizard.levelsOffered')}</dt>
                <dd>{values.educationLevels.map((c) => t(`wizard.levels.${c}.name`)).join(', ')}</dd>
                <dt className="text-muted-foreground">{t('wizard.streams')}</dt>
                <dd>{values.streams}</dd>
                <dt className="text-muted-foreground">{t('wizard.steps.calendar')}</dt>
                <dd>{values.includeCalendar ? t('wizard.calendarSummary', { year: values.academicYear.name, count: values.terms.length }) : t('wizard.noCalendar')}</dd>
                <dt className="text-muted-foreground">{t('wizard.steps.administrator')}</dt>
                <dd>{values.administrator.firstName} {values.administrator.lastName} ({values.administrator.username.toLowerCase()})</dd>
              </dl>
            )}

            {submitError && <p role="alert" className="text-sm text-destructive">{submitError}</p>}

            <div className="flex justify-between gap-2 pt-2">
              <Button type="button" variant="outline" disabled={step === 0 || isSubmitting} onClick={() => setStep((s) => s - 1)}>
                <ChevronLeft /> {t('common.previous')}
              </Button>
              {STEPS[step] === 'review' ? (
                <Button type="submit" disabled={isSubmitting}>{isSubmitting ? t('common.pleaseWait') : t('wizard.submit')}</Button>
              ) : (
                <Button type="submit">{t('common.next')} <ChevronRight /></Button>
              )}
            </div>
          </CardContent>
        </Card>
      </form>
    </div>
  )
}
