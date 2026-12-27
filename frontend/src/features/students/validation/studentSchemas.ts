import { z } from 'zod'
import { normalizeTzPhone } from '@/core/utils/format'

const name = z.string().trim().min(1, 'validation.required').max(100)
const optionalText = (max: number) => z.string().trim().max(max).optional()
const phone = z.string().trim().min(1, 'validation.required').refine((v) => normalizeTzPhone(v) !== null, 'validation.phoneInvalid')
const optionalEmail = z.union([z.literal(''), z.email('validation.emailInvalid')]).optional()
const today = () => new Date().toISOString().slice(0, 10)

export const guardianSchema = z.object({
  guardianId: z.string().optional(),
  firstName: name,
  lastName: name,
  phone,
  email: optionalEmail,
  occupation: optionalText(100),
  relationship: z.string().min(1, 'validation.required'),
  primaryContact: z.boolean(),
  feeResponsible: z.boolean(),
})
export type GuardianValues = z.infer<typeof guardianSchema>

export const studentDetailsSchema = z.object({
  firstName: name,
  middleName: optionalText(100),
  lastName: name,
  gender: z.string().optional(),
  dateOfBirth: z.string().optional().refine((v) => !v || v < today(), 'students.validation.birthPast'),
  nationality: optionalText(100),
  admissionDate: z.string().optional(),
})
export type StudentDetailsValues = z.infer<typeof studentDetailsSchema>

export const admissionSchema = studentDetailsSchema.extend({
  admissionNumber: z.string().trim().max(50).regex(/^[A-Za-z0-9/_.-]*$/, 'students.validation.admissionNumber').optional(),
  academicYearId: z.string().min(1, 'validation.required'),
  classId: z.string().min(1, 'students.validation.classRequired'),
  boarder: z.boolean(),
  region: optionalText(100),
  district: optionalText(100),
  ward: optionalText(100),
  address: optionalText(500),
  guardians: z.array(guardianSchema).min(1, 'students.validation.guardianRequired').max(6),
}).refine((v) => v.guardians.filter((g) => g.primaryContact).length === 1, {
  path: ['guardians'], message: 'students.validation.onePrimary',
})
export type AdmissionValues = z.infer<typeof admissionSchema>

export const addressSchema = z.object({
  address: optionalText(500),
  region: optionalText(100),
  district: optionalText(100),
  ward: optionalText(100),
})
export type AddressValues = z.infer<typeof addressSchema>

export const medicalSchema = z.object({
  recordType: z.string().min(1, 'validation.required'),
  description: z.string().trim().min(1, 'validation.required').max(2000),
})
export type MedicalValues = z.infer<typeof medicalSchema>

export const disciplineSchema = z.object({
  incidentDate: z.string().min(1, 'validation.dateRequired').refine((v) => v <= today(), 'students.validation.notFuture'),
  description: z.string().trim().min(1, 'validation.required').max(2000),
  actionTaken: optionalText(2000),
})
export type DisciplineValues = z.infer<typeof disciplineSchema>

export const reasonSchema = z.object({ reason: z.string().trim().min(1, 'validation.required').max(1000) })

/** Drops empty optional strings so the API receives undefined rather than "". */
export function clean<T extends Record<string, unknown>>(values: T): T {
  return Object.fromEntries(Object.entries(values).map(([k, v]) => [k, v === '' ? undefined : v])) as T
}
