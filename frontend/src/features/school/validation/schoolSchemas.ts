import { z } from 'zod'
import { normalizeTzPhone } from '@/core/utils/format'

/** Error messages are translation keys. */
const optionalPhone = z
  .string()
  .trim()
  .optional()
  .refine((value) => !value || normalizeTzPhone(value) !== null, 'validation.phoneInvalid')

const isoDate = z.string().regex(/^\d{4}-\d{2}-\d{2}$/, 'validation.dateRequired')

export const schoolDetailsSchema = z.object({
  name: z.string().trim().min(2, 'validation.required').max(200),
  registrationNumber: z.string().trim().max(100).optional(),
  schoolType: z.enum(['GOVERNMENT', 'PRIVATE', 'FAITH_BASED', 'COMMUNITY']).optional(),
  email: z.union([z.literal(''), z.email('validation.emailInvalid')]).optional(),
  phone: optionalPhone,
  address: z.string().trim().max(500).optional(),
})
export type SchoolDetailsValues = z.infer<typeof schoolDetailsSchema>

export const academicYearSchema = z
  .object({ name: z.string().trim().min(1, 'validation.required').max(30), startDate: isoDate, endDate: isoDate })
  .refine((v) => v.endDate > v.startDate, { path: ['endDate'], message: 'validation.endAfterStart' })
export type AcademicYearValues = z.infer<typeof academicYearSchema>

export const termSchema = z
  .object({
    name: z.string().trim().max(50).optional(),
    termNumber: z.number('validation.required').int().min(1, 'validation.termNumber').max(6, 'validation.termNumber'),
    startDate: isoDate,
    endDate: isoDate,
  })
  .refine((v) => v.endDate > v.startDate, { path: ['endDate'], message: 'validation.endAfterStart' })
export type TermValues = z.infer<typeof termSchema>

export const gradeSchema = z.object({
  name: z.string().trim().min(1, 'validation.required').max(100),
  code: z.string().trim().regex(/^[A-Za-z0-9_]{1,30}$/, 'validation.codeInvalid'),
  sequenceNumber: z.number('validation.required').int().min(1, 'validation.positive'),
})
export type GradeValues = z.infer<typeof gradeSchema>

export const streamSchema = z.object({
  name: z.string().trim().min(1, 'validation.required').max(50),
  code: z.string().trim().max(20).optional(),
})
export type StreamValues = z.infer<typeof streamSchema>

export const classSchema = z.object({
  gradeLevelId: z.string().min(1, 'validation.required'),
  streamId: z.string().optional(),
  name: z.string().trim().max(100).optional(),
  capacity: z.number().int().min(1, 'validation.positive').max(500).optional(),
})
export type ClassValues = z.infer<typeof classSchema>

export const editClassSchema = z.object({
  name: z.string().trim().min(1, 'validation.required').max(100),
  capacity: z.number().int().min(1, 'validation.positive').max(500).optional(),
  active: z.boolean(),
})
export type EditClassValues = z.infer<typeof editClassSchema>

export const classroomSchema = z.object({
  name: z.string().trim().min(1, 'validation.required').max(100),
  code: z.string().trim().min(1, 'validation.required').max(30),
  roomType: z.enum(['CLASSROOM', 'LAB', 'COMPUTER_LAB', 'HALL', 'LIBRARY', 'WORKSHOP', 'OTHER']),
  capacity: z.number().int().min(1, 'validation.positive').max(2000).optional(),
})
export type ClassroomValues = z.infer<typeof classroomSchema>

const password = z
  .string()
  .min(8, 'validation.passwordLength')
  .max(128)
  .refine((v) => /[A-Za-z]/.test(v) && /\d/.test(v), 'validation.passwordWeak')

export const onboardingSchema = z
  .object({
    schoolCode: z.string().trim().regex(/^[A-Za-z0-9]{2,20}$/, 'validation.schoolCode'),
    school: schoolDetailsSchema,
    currencyCode: z.string().regex(/^[A-Za-z]{3}$/, 'validation.required'),
    educationLevels: z.array(z.enum(['PRE_PRIMARY', 'PRIMARY', 'O_LEVEL', 'A_LEVEL'])).min(1, 'validation.levelRequired'),
    streams: z.string().trim().max(200),
    includeCalendar: z.boolean(),
    academicYear: z.object({ name: z.string().trim().max(30), startDate: z.string(), endDate: z.string() }),
    terms: z.array(z.object({ name: z.string().trim().max(50), termNumber: z.number().int(), startDate: z.string(), endDate: z.string() })),
    administrator: z.object({
      username: z.string().trim().min(3, 'validation.usernameInvalid').max(50).regex(/^[A-Za-z0-9._-]+$/, 'validation.usernameInvalid'),
      email: z.union([z.literal(''), z.email('validation.emailInvalid')]).optional(),
      phone: optionalPhone,
      firstName: z.string().trim().min(1, 'validation.required').max(100),
      lastName: z.string().trim().min(1, 'validation.required').max(100),
      password,
      confirmPassword: z.string(),
    }),
  })
  .refine((v) => v.administrator.password === v.administrator.confirmPassword, {
    path: ['administrator', 'confirmPassword'],
    message: 'validation.passwordMismatch',
  })
  .refine((v) => !v.includeCalendar || (v.academicYear.name && v.academicYear.endDate > v.academicYear.startDate), {
    path: ['academicYear', 'endDate'],
    message: 'validation.endAfterStart',
  })
export type OnboardingValues = z.infer<typeof onboardingSchema>
export { password as passwordSchema }
