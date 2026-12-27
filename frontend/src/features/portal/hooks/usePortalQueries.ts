import { useEffect } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useAuthStore } from '@/core/auth/authStore'
import { portalApi } from '../api/portalApi'
import type { PayNowInput } from '../types'

/** Portal data changes slowly; keep it fresh for five minutes so slow connections are not hit on every tab switch. */
const PORTAL_STALE = 5 * 60_000

export const portalKeys = {
  all: ['portal'] as const,
  children: () => [...portalKeys.all, 'children'] as const,
  child: (studentId: string) => [...portalKeys.all, 'child', studentId] as const,
  overview: (studentId: string) => [...portalKeys.child(studentId), 'overview'] as const,
  calendar: (studentId: string, from: string, to: string) => [...portalKeys.child(studentId), 'calendar', from, to] as const,
  announcements: (studentId: string) => [...portalKeys.child(studentId), 'announcements'] as const,
  reportCards: (studentId: string) => [...portalKeys.child(studentId), 'report-cards'] as const,
  assignments: (studentId: string) => [...portalKeys.child(studentId), 'assignments'] as const,
  timetable: (studentId: string) => [...portalKeys.child(studentId), 'timetable'] as const,
  fees: (studentId: string) => [...portalKeys.child(studentId), 'fees'] as const,
}

export function usePortalChildren() {
  return useQuery({ queryKey: portalKeys.children(), queryFn: portalApi.children, staleTime: PORTAL_STALE })
}

/**
 * The child being viewed: the one chosen before (kept in the auth store), or the first one. A choice that no longer
 * belongs to the account (another parent signed in on this phone) is replaced.
 */
export function useSelectedChild() {
  const children = usePortalChildren()
  const selectedId = useAuthStore((state) => state.selectedChildId)
  const selectChild = useAuthStore((state) => state.selectChild)
  const list = children.data ?? []
  const selected = list.find((c) => c.studentId === selectedId) ?? list[0]
  useEffect(() => {
    if (selected && selected.studentId !== selectedId) selectChild(selected.studentId)
  }, [selected, selectedId, selectChild])
  return { children, list, selected, selectChild }
}

export function useChildOverview(studentId?: string) {
  return useQuery({
    queryKey: portalKeys.overview(studentId ?? ''),
    queryFn: () => portalApi.overview(studentId!),
    enabled: Boolean(studentId),
    staleTime: PORTAL_STALE,
  })
}

export function useChildCalendar(studentId: string | undefined, from: string, to: string) {
  return useQuery({
    queryKey: portalKeys.calendar(studentId ?? '', from, to),
    queryFn: () => portalApi.calendar(studentId!, from, to),
    enabled: Boolean(studentId),
    staleTime: PORTAL_STALE,
  })
}

export function useChildAnnouncements(studentId?: string) {
  return useQuery({
    queryKey: portalKeys.announcements(studentId ?? ''),
    queryFn: () => portalApi.announcements(studentId!),
    enabled: Boolean(studentId),
    staleTime: PORTAL_STALE,
  })
}

export function useChildReportCards(studentId?: string) {
  return useQuery({
    queryKey: portalKeys.reportCards(studentId ?? ''),
    queryFn: () => portalApi.reportCards(studentId!),
    enabled: Boolean(studentId),
    staleTime: PORTAL_STALE,
  })
}

export function useChildAssignments(studentId?: string) {
  return useQuery({
    queryKey: portalKeys.assignments(studentId ?? ''),
    queryFn: () => portalApi.assignments(studentId!),
    enabled: Boolean(studentId),
    staleTime: PORTAL_STALE,
  })
}

export function useChildTimetable(studentId?: string) {
  return useQuery({
    queryKey: portalKeys.timetable(studentId ?? ''),
    queryFn: () => portalApi.timetable(studentId!),
    enabled: Boolean(studentId),
    staleTime: 30 * 60_000,
  })
}

export function useChildFees(studentId?: string) {
  return useQuery({
    queryKey: portalKeys.fees(studentId ?? ''),
    queryFn: () => portalApi.fees(studentId!),
    enabled: Boolean(studentId),
    staleTime: 60_000,
  })
}

export function usePayNow(studentId: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (input: PayNowInput) => portalApi.payNow(studentId, input),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: portalKeys.child(studentId) }),
  })
}
