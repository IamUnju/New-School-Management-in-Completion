export type GridView = 'CLASS' | 'TEACHER' | 'ROOM'

export interface Period {
  id: string
  levelId?: string
  name: string
  sequenceNumber: number
  startTime: string
  endTime: string
  breakPeriod: boolean
}

export interface TimetableVersion {
  id: string
  academicYearId: string
  termId?: string
  name: string
  status: 'DRAFT' | 'PUBLISHED' | 'ARCHIVED'
  generatedAt: string
  publishedAt?: string
  solverScore?: string
  unassignedLessons: number
  entries: number
}

export interface GenerationJob {
  jobId: string
  status: 'SOLVING' | 'SAVING' | 'COMPLETED' | 'FAILED'
  name: string
  academicYearId: string
  termId?: string
  startedAt: string
  elapsedSeconds: number
  timeLimitSeconds: number
  progressPercent: number
  bestScore?: string
  lessons: number
  unassignedLessons?: number
  versionId?: string
  message?: string
  warnings: string[]
}

export interface GridCell {
  entryId: string
  dayOfWeek: number
  periodId: string
  classId: string
  className?: string
  subjectId: string
  subjectCode?: string
  subjectName?: string
  teacherId: string
  teacherName?: string
  classroomId?: string
  roomName?: string
}

export interface TimetableGrid {
  versionId: string
  versionName: string
  versionStatus: TimetableVersion['status']
  view: GridView
  targetId: string
  title: string
  days: number[]
  rows: { periodId: string; name: string; startTime: string; endTime: string; breakPeriod: boolean }[]
  cells: GridCell[]
}

export interface TimetableChange {
  id: string
  entryId: string
  date: string
  reason?: string
  teacherId: string
  teacherName?: string
  replacementTeacherId?: string
  replacementTeacherName?: string
  className?: string
  subjectName?: string
  periodName: string
  startTime: string
  endTime: string
}
