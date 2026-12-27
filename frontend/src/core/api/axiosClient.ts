import axios, { AxiosError, type AxiosRequestConfig, type InternalAxiosRequestConfig } from 'axios'
import { API_BASE_URL, SCHOOL_HEADER } from '@/core/constants'
import { useAuthStore } from '@/core/auth/authStore'
import { endpoints } from './endpoints'
import type { ApiResponse, ProblemDetail } from './types'
import type { LoginResponse } from '@/core/auth/types'
import i18n from '@/app/providers/i18n'

export const axiosClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: 30_000,
  headers: { 'Content-Type': 'application/json' },
})

/** Bare client for the refresh call so it never recurses through the interceptors. */
const refreshClient = axios.create({ baseURL: API_BASE_URL, timeout: 15_000 })

axiosClient.interceptors.request.use((config) => {
  const { accessToken, selectedSchoolId, user } = useAuthStore.getState()
  if (accessToken) config.headers.set('Authorization', `Bearer ${accessToken}`)
  if (user?.superAdministrator && selectedSchoolId) config.headers.set(SCHOOL_HEADER, selectedSchoolId)
  config.headers.set('Accept-Language', i18n.language || 'sw')
  return config
})

let refreshInFlight: Promise<string | null> | null = null

/** Single-flight refresh: concurrent 401s share one refresh request; refresh tokens rotate on use. */
async function refreshAccessToken(): Promise<string | null> {
  const { refreshToken, startSession, clearSession } = useAuthStore.getState()
  if (!refreshToken) return null
  try {
    // the refresh response also carries the user's current roles and permissions
    const response = await refreshClient.post<ApiResponse<LoginResponse>>(endpoints.auth.refresh, { refreshToken })
    startSession(response.data.data)
    return response.data.data.accessToken
  } catch {
    clearSession()
    return null
  }
}

type RetriableConfig = InternalAxiosRequestConfig & { _retried?: boolean }

axiosClient.interceptors.response.use(
  (response) => response,
  async (error: AxiosError<ProblemDetail>) => {
    const original = error.config as RetriableConfig | undefined
    const isAuthCall = original?.url?.startsWith('/auth/')
    if (error.response?.status === 401 && original && !original._retried && !isAuthCall) {
      original._retried = true
      refreshInFlight ??= refreshAccessToken().finally(() => {
        refreshInFlight = null
      })
      const token = await refreshInFlight
      if (token) {
        original.headers.set('Authorization', `Bearer ${token}`)
        return axiosClient(original)
      }
    }
    return Promise.reject(error)
  },
)

/** Extracts a user-facing message from an RFC 7807 error. */
export function problemMessage(error: unknown, fallback: string): string {
  if (axios.isAxiosError<ProblemDetail>(error)) {
    return error.response?.data?.detail ?? error.response?.data?.title ?? fallback
  }
  return fallback
}

export async function apiGet<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
  const response = await axiosClient.get<ApiResponse<T>>(url, config)
  return response.data.data
}

export async function apiPost<T, B = unknown>(url: string, body?: B, config?: AxiosRequestConfig): Promise<T> {
  const response = await axiosClient.post<ApiResponse<T>>(url, body, config)
  return response.data.data
}

export async function apiPut<T, B = unknown>(url: string, body?: B, config?: AxiosRequestConfig): Promise<T> {
  const response = await axiosClient.put<ApiResponse<T>>(url, body, config)
  return response.data.data
}

export async function apiPatch<T, B = unknown>(url: string, body?: B, config?: AxiosRequestConfig): Promise<T> {
  const response = await axiosClient.patch<ApiResponse<T>>(url, body, config)
  return response.data.data
}

export async function apiGetPage<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
  const response = await axiosClient.get<T>(url, config)
  return response.data
}

export async function apiDelete(url: string, config?: AxiosRequestConfig): Promise<void> {
  await axiosClient.delete(url, config)
}
