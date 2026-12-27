export type SchoolType = 'GOVERNMENT' | 'PRIVATE' | 'FAITH_BASED' | 'COMMUNITY'
export type CalendarStatus = 'PLANNED' | 'ACTIVE' | 'CLOSED'
export type RoomType = 'CLASSROOM' | 'LAB' | 'COMPUTER_LAB' | 'HALL' | 'LIBRARY' | 'WORKSHOP' | 'OTHER'
export type SettingDataType = 'STRING' | 'NUMBER' | 'BOOLEAN' | 'JSON' | 'DATE'
export type EducationLevelCode = 'PRE_PRIMARY' | 'PRIMARY' | 'O_LEVEL' | 'A_LEVEL'

export const SCHOOL_TYPES: SchoolType[] = ['GOVERNMENT', 'PRIVATE', 'FAITH_BASED', 'COMMUNITY']
export const ROOM_TYPES: RoomType[] = ['CLASSROOM', 'LAB', 'COMPUTER_LAB', 'HALL', 'LIBRARY', 'WORKSHOP', 'OTHER']
export const EDUCATION_LEVEL_CODES: EducationLevelCode[] = ['PRE_PRIMARY', 'PRIMARY', 'O_LEVEL', 'A_LEVEL']

export interface School {
  id: string
  code: string
  name: string
  registrationNumber?: string
  schoolType?: SchoolType
  email?: string
  phone?: string
  address?: string
  logoUrl?: string
  countryCode: string
  currencyCode: string
  active: boolean
  createdAt: string
}

export interface SchoolDetails {
  name: string
  registrationNumber?: string
  schoolType?: SchoolType
  email?: string
  phone?: string
  address?: string
}

export interface Term {
  id: string
  name: string
  termNumber: number
  startDate: string
  endDate: string
  status: CalendarStatus
}

export interface AcademicYear {
  id: string
  name: string
  startDate: string
  endDate: string
  current: boolean
  status: CalendarStatus
  terms: Term[]
}

export interface AcademicYearInput {
  name: string
  startDate: string
  endDate: string
}

export interface TermInput {
  name?: string
  termNumber: number
  startDate: string
  endDate: string
}

export interface GradeLevel {
  id: string
  name: string
  code: string
  sequenceNumber: number
}

export interface EducationLevel {
  id: string
  name: string
  code: string
  sequenceNumber: number
  gradeLevels: GradeLevel[]
}

export interface Stream {
  id: string
  name: string
  code: string
}

export interface SchoolClass {
  id: string
  name: string
  academicYearId: string
  academicYearName: string
  gradeLevelId: string
  gradeLevelName: string
  gradeSequence: number
  streamId?: string
  streamName?: string
  capacity?: number
  classTeacherId?: string
  classTeacherName?: string
  status: 'ACTIVE' | 'INACTIVE'
}

export interface Classroom {
  id: string
  name: string
  code: string
  roomType: RoomType
  capacity?: number
}

export interface Setting {
  key: string
  value?: string
  dataType: SettingDataType
}

export interface OnboardSchoolInput {
  schoolCode: string
  school: SchoolDetails
  currencyCode: string
  educationLevels: EducationLevelCode[]
  streams: string[]
  academicYear?: AcademicYearInput
  terms: TermInput[]
  administrator: {
    username: string
    email?: string
    phone?: string
    firstName: string
    lastName: string
    password: string
  }
}

export interface OnboardSchoolResult {
  school: School
  administratorUserId: string
  administratorUsername: string
}
