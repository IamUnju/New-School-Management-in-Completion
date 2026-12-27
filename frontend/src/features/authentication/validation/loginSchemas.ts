import { z } from 'zod'
import { normalizeTzPhone } from '@/core/utils/format'

/** Messages are translation keys, resolved by the form. */
export const passwordLoginSchema = z.object({
  identifier: z.string().trim().min(3, 'validation.identifierRequired'),
  password: z.string().min(1, 'validation.passwordRequired'),
})

export const phoneSchema = z.object({
  phone: z
    .string()
    .trim()
    .refine((value) => normalizeTzPhone(value) !== null, 'validation.phoneInvalid'),
})

export const otpCodeSchema = z.object({
  code: z.string().trim().regex(/^\d{6}$/, 'validation.otpInvalid'),
})

export type PasswordLoginValues = z.infer<typeof passwordLoginSchema>
export type PhoneValues = z.infer<typeof phoneSchema>
export type OtpCodeValues = z.infer<typeof otpCodeSchema>
