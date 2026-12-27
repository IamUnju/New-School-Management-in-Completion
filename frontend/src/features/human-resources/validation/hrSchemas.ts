import { z } from 'zod'
import { normalizeTzPhone } from '@/core/utils/format'

const optionalText = (max: number) => z.string().trim().max(max).optional()

export const employeeSchema = z.object({
  firstName: z.string().trim().min(1, 'validation.required').max(100),
  middleName: optionalText(100),
  lastName: z.string().trim().min(1, 'validation.required').max(100),
  gender: z.string().optional(),
  dateOfBirth: z.string().optional(),
  phone: z.string().trim().optional().refine((v) => !v || normalizeTzPhone(v) !== null, 'validation.phoneInvalid'),
  email: z.union([z.literal(''), z.email('validation.emailInvalid')]).optional(),
  departmentId: z.string().optional(),
  positionId: z.string().optional(),
  employmentDate: z.string().optional(),
  isTeacher: z.boolean(),
  registrationNumber: optionalText(100),
  specialization: optionalText(150),
  maxPeriodsPerWeek: z.number().int().min(1, 'validation.positive').max(60).optional(),
  bankName: optionalText(100),
  bankAccountNumber: z.string().trim().max(50).optional().refine((v) => !v || /^[0-9A-Za-z -]{4,50}$/.test(v), 'validation.accountInvalid'),
  tinNumber: optionalText(30),
  nssfNumber: optionalText(30),
}).refine((v) => !v.bankAccountNumber || Boolean(v.bankName), { path: ['bankName'], message: 'validation.required' })
export type EmployeeValues = z.infer<typeof employeeSchema>

export const loginSchema = z.object({
  username: z.string().trim().min(3, 'validation.usernameInvalid').max(50).regex(/^[A-Za-z0-9._-]+$/, 'validation.usernameInvalid'),
  password: z.string().min(8, 'validation.passwordLength').refine((v) => /[A-Za-z]/.test(v) && /\d/.test(v), 'validation.passwordWeak'),
})
export type LoginValues = z.infer<typeof loginSchema>
