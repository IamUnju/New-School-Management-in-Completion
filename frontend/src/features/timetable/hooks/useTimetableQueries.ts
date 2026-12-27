import { useQuery } from '@tanstack/react-query'
import { useSchoolKey, useSchoolMutation } from '@/features/school/hooks/useSchoolQueries'
import { timetableApi } from '../api/timetableApi'
import type { GridView } from '../types'

export const timetableKeys = {
  all: (school: string) => ['timetable', school] as const,
  periods: (school: string) => ['timetable', school, 'periods'] as const,
  versions: (school: string, yearId?: string) => ['timetable', school, 'versions', yearId ?? 'all'] as const,
  grid: (school: string, versionId: string, view: GridView, targetId: string) => ['timetable', school, 'grid', versionId, view, targetId] as const,
  mine: (school: string) => ['timetable', school, 'mine'] as const,
  changes: (school: string, date: string) => ['timetable', school, 'changes', date] as const,
  rooms: (school: string, classroomId: string) => ['timetable', school, 'rooms', classroomId] as const,
}

export function usePeriods() {
  const school = useSchoolKey()
  return useQuery({ queryKey: timetableKeys.periods(school), queryFn: timetableApi.periods, enabled: school !== 'none' })
}

export function useVersions(yearId?: string) {
  const school = useSchoolKey()
  return useQuery({ queryKey: timetableKeys.versions(school, yearId), queryFn: () => timetableApi.versions(yearId), enabled: school !== 'none' })
}

export function useGrid(versionId?: string, view?: GridView, targetId?: string) {
  const school = useSchoolKey()
  return useQuery({
    queryKey: timetableKeys.grid(school, versionId ?? '', view ?? 'CLASS', targetId ?? ''),
    queryFn: () => timetableApi.grid(versionId!, view!, targetId!),
    enabled: school !== 'none' && Boolean(versionId && view && targetId),
  })
}

export function useMyTimetable(enabled: boolean) {
  const school = useSchoolKey()
  return useQuery({ queryKey: timetableKeys.mine(school), queryFn: timetableApi.mine, enabled: enabled && school !== 'none', retry: false })
}

export function useChanges(date: string) {
  const school = useSchoolKey()
  return useQuery({ queryKey: timetableKeys.changes(school, date), queryFn: () => timetableApi.changes(date), enabled: school !== 'none' && Boolean(date) })
}

export function useRoomAvailability(classroomId?: string) {
  const school = useSchoolKey()
  return useQuery({
    queryKey: timetableKeys.rooms(school, classroomId ?? ''),
    queryFn: () => timetableApi.roomAvailability(classroomId!),
    enabled: school !== 'none' && Boolean(classroomId),
  })
}

export function useTimetableMutation<V, R>(fn: (variables: V) => Promise<R>, successKey = 'common.saved') {
  return useSchoolMutation(fn, (school) => [timetableKeys.all(school)], successKey)
}
