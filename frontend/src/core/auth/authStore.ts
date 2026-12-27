import { create } from 'zustand'
import { persist, createJSONStorage } from 'zustand/middleware'
import type { AuthTokens, LoginResponse, SessionUser } from './types'
import { clearPrivateCaches } from '@/app/pwa'

interface AuthState {
  accessToken: string | null
  refreshToken: string | null
  user: SessionUser | null
  /** School chosen by a Super Administrator (sent as X-School-Id). */
  selectedSchoolId: string | null
  /** Child currently viewed in the parent portal. */
  selectedChildId: string | null
  startSession: (login: LoginResponse) => void
  setTokens: (tokens: AuthTokens) => void
  setUser: (user: SessionUser) => void
  clearSession: () => void
  selectSchool: (schoolId: string | null) => void
  selectChild: (studentId: string | null) => void
}

/** Client-only auth state. Server data lives in TanStack Query, never here. */
export const useAuthStore = create<AuthState>()(
  persist(
    (set) => ({
      accessToken: null,
      refreshToken: null,
      user: null,
      selectedSchoolId: null,
      selectedChildId: null,
      startSession: ({ user, ...tokens }) =>
        set({ user, accessToken: tokens.accessToken, refreshToken: tokens.refreshToken }),
      setTokens: (tokens) => set({ accessToken: tokens.accessToken, refreshToken: tokens.refreshToken }),
      setUser: (user) => set({ user }),
      clearSession: () => {
        // saved offline copies of a family's data must not survive sign-out on a shared phone
        clearPrivateCaches()
        set({ accessToken: null, refreshToken: null, user: null, selectedSchoolId: null, selectedChildId: null })
      },
      selectSchool: (selectedSchoolId) => set({ selectedSchoolId }),
      selectChild: (selectedChildId) => set({ selectedChildId }),
    }),
    {
      name: 'sms-auth',
      storage: createJSONStorage(() => localStorage),
      partialize: (state) => ({
        refreshToken: state.refreshToken,
        accessToken: state.accessToken,
        user: state.user,
        selectedSchoolId: state.selectedSchoolId,
        selectedChildId: state.selectedChildId,
      }),
    },
  ),
)

export const useIsAuthenticated = () => useAuthStore((state) => Boolean(state.accessToken && state.user))
