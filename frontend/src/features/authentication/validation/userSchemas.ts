import { z } from 'zod'
import { normalizeTzPhone } from '@/core/utils/format'

const password = z
  .string()
  .min(8, 'validation.passwordLength')
  .max(128)
  .refine((v) => /[A-Za-z]/.test(v) && /\d/.test(v), 'validation.passwordWeak')

const optionalPhone = z
  .string()
  .trim()
  .optional()
  .refine((value) => !value || normalizeTzPhone(value) !== null, 'validation.phoneInvalid')

const optionalEmail = z.union([z.literal(''), z.email('validation.emailInvalid')]).optional()

export const createUserSchema = z.object({
  username: z.string().trim().min(3, 'validation.usernameInvalid').max(50).regex(/^[A-Za-z0-9._-]+$/, 'validation.usernameInvalid'),
  firstName: z.string().trim().min(1, 'validation.required').max(100),
  lastName: z.string().trim().min(1, 'validation.required').max(100),
  email: optionalEmail,
  phone: optionalPhone,
  password,
  roleIds: z.array(z.string()).min(1, 'validation.roleRequired'),
})
export type CreateUserValues = z.infer<typeof createUserSchema>

export const updateUserSchema = z.object({
  firstName: z.string().trim().min(1, 'validation.required').max(100),
  lastName: z.string().trim().min(1, 'validation.required').max(100),
  email: optionalEmail,
  phone: optionalPhone,
})
export type UpdateUserValues = z.infer<typeof updateUserSchema>

export const roleSchema = z.object({
  name: z.string().trim().min(2, 'validation.required').max(100),
  description: z.string().trim().max(500).optional(),
  permissionCodes: z.array(z.string()),
})
export type RoleValues = z.infer<typeof roleSchema>

export const newPasswordSchema = z
  .object({ password, confirmPassword: z.string() })
  .refine((v) => v.password === v.confirmPassword, { path: ['confirmPassword'], message: 'validation.passwordMismatch' })
export type NewPasswordValues = z.infer<typeof newPasswordSchema>

export const changePasswordSchema = z
  .object({ currentPassword: z.string().min(1, 'validation.passwordRequired'), password, confirmPassword: z.string() })
  .refine((v) => v.password === v.confirmPassword, { path: ['confirmPassword'], message: 'validation.passwordMismatch' })
export type ChangePasswordValues = z.infer<typeof changePasswordSchema>

export const resetConfirmSchema = z
  .object({ code: z.string().trim().regex(/^\d{6}$/, 'validation.otpInvalid'), password, confirmPassword: z.string() })
  .refine((v) => v.password === v.confirmPassword, { path: ['confirmPassword'], message: 'validation.passwordMismatch' })
export type ResetConfirmValues = z.infer<typeof resetConfirmSchema>

/** Strips empty optional fields before sending, and normalises the phone to E.164. */
export function cleanContact<T extends { email?: string; phone?: string }>(values: T): T {
  return {
    ...values,
    email: values.email ? values.email : undefined,
    phone: values.phone ? (normalizeTzPhone(values.phone) ?? values.phone) : undefined,
  }
}
