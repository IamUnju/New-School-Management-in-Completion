export type SubjectCategory = 'CORE' | 'LANGUAGE' | 'MATHEMATICS' | 'SCIENCE' | 'ARTS' | 'BUSINESS' | 'TECHNICAL' | 'RELIGION' | 'PRACTICAL' | 'EARLY_YEARS'
export const SUBJECT_CATEGORIES: SubjectCategory[] = ['CORE', 'LANGUAGE', 'MATHEMATICS', 'SCIENCE', 'ARTS', 'BUSINESS', 'TECHNICAL', 'RELIGION', 'PRACTICAL', 'EARLY_YEARS']
export type CombinationSubjectType = 'PRINCIPAL' | 'SUBSIDIARY' | 'COMPULSORY'
export type ActivityType = 'OPENING' | 'MIDTERM_BREAK' | 'EXAMS' | 'CLOSING' | 'HOLIDAY' | 'SPORTS' | 'MEETING' | 'OTHER'
export const ACTIVITY_TYPES: ActivityType[] = ['OPENING', 'MIDTERM_BREAK', 'EXAMS', 'CLOSING', 'HOLIDAY', 'SPORTS', 'MEETING', 'OTHER']
export const ROOM_TYPES = ['LAB', 'COMPUTER_LAB', 'HALL', 'LIBRARY', 'WORKSHOP'] as const

export interface Subject {
  id: string
  code: string
  name: string
  category?: SubjectCategory
  description?: string
  active: boolean
}

export interface Curriculum {
  id: string
  code: string
  name: string
  description?: string
  levelIds: string[]
  subjects: { gradeLevelId: string; subjectId: string; subjectCode: string; subjectName: string; compulsory: boolean }[]
}

export interface Combination {
  id: string
  code: string
  name?: string
  levelId: string
  subjects: { subjectId: string; subjectCode: string; subjectName: string; type: CombinationSubjectType }[]
}

export interface ClassSubject {
  id: string
  classId: string
  className?: string
  academicYearId: string
  subjectId: string
  subjectCode: string
  subjectName: string
  subjectCategory?: SubjectCategory
  periodsPerWeek: number
  doublePeriods: number
  requiresRoomType?: string
  active: boolean
  compulsory: boolean
  teacherId?: string
  teacherName?: string
  electiveStudents: number
}

export interface TeacherLoad {
  employeeId: string
  employeeNumber: string
  fullName: string
  status: string
  specialization?: string
  maxPeriodsPerWeek?: number
  assignedPeriods: number
  classSubjects: number
}

export interface StudentSubjects {
  enrollmentId: string
  classId: string
  className: string
  levelCode: string
  combinationId?: string
  subjects: { classSubjectId: string; subjectId: string; subjectCode: string; subjectName: string; compulsory: boolean; selected: boolean }[]
}

export interface CalendarItem {
  id: string
  termId?: string
  title: string
  startDate: string
  endDate?: string
  activityType: ActivityType
}

export interface ActivityCalendar {
  id: string
  academicYearId: string
  name: string
  status: 'DRAFT' | 'PUBLISHED'
  items: CalendarItem[]
}
