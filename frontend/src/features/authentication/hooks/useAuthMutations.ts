import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router'
import { useAuthStore } from '@/core/auth/authStore'
import { authApi } from '../api/authApi'
import type { OtpVerifyRequest, PasswordLoginRequest } from '../types'

export function useLogin() {
  const startSession = useAuthStore((state) => state.startSession)
  const navigate = useNavigate()
  return useMutation({
    mutationFn: (body: PasswordLoginRequest) => authApi.login(body),
    onSuccess: (response) => {
      startSession(response)
      navigate('/', { replace: true })
    },
  })
}

export function useRequestOtp() {
  return useMutation({ mutationFn: (phone: string) => authApi.requestOtp({ phone }) })
}

export function useVerifyOtp() {
  const startSession = useAuthStore((state) => state.startSession)
  const navigate = useNavigate()
  return useMutation({
    mutationFn: (body: OtpVerifyRequest) => authApi.verifyOtp(body),
    onSuccess: (response) => {
      startSession(response)
      navigate('/', { replace: true })
    },
  })
}

export function useLogout() {
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  return useMutation({
    mutationFn: async () => {
      const { refreshToken } = useAuthStore.getState()
      if (refreshToken) await authApi.logout(refreshToken).catch(() => undefined)
    },
    onSettled: () => {
      useAuthStore.getState().clearSession()
      queryClient.clear()
      navigate('/login', { replace: true })
    },
  })
}
