export type ExaminationStatus = 'PLANNED' | 'REGISTRATION_OPEN' | 'IN_PROGRESS' | 'MARKING' | 'RESULTS_PUBLISHED' | 'CLOSED'
export type ExaminationType = 'MIDTERM' | 'TERMINAL' | 'ANNUAL' | 'MOCK'
export const EXAMINATION_TYPES: ExaminationType[] = ['MIDTERM', 'TERMINAL', 'ANNUAL', 'MOCK']
export type CandidateFilter = 'ALL' | 'WITH_NUMBER' | 'WITHOUT_NUMBER' | 'REVIEW'

export interface ClearanceRule {
  id?: string
  gradeLevelId?: string
  gradeLevelName?: string
  minimumPercentPaid: number | string
  includeArrears: boolean
}

export interface Examination {
  id: string
  academicYearId: string
  termId: string
  termName: string
  name: string
  type: ExaminationType
  startDate?: string
  endDate?: string
  status: ExaminationStatus
  nextStatus?: ExaminationStatus
  issuesNumbers: boolean
  numbersIssued: number
  clearanceRules: ClearanceRule[]
}

export interface Candidate {
  studentId: string
  studentName?: string
  admissionNumber?: string
  classId: string
  className?: string
  gradeLevelId?: string
  billed?: string | number
  paid?: string | number
  arrears?: string | number
  paidPercent?: string | number
  requiredPercent?: string | number
  cleared: boolean
  number?: {
    id: string
    examinationNumber: string
    status: 'ACTIVE' | 'CANCELLED'
    issuedVia: 'AUTO_PAYMENT' | 'MANUAL_OVERRIDE'
    issuedAt: string
    overrideReason?: string
    overrideByName?: string
    reviewRequired: boolean
    reviewReason?: string
  }
}

export interface ExaminationNumber {
  id: string
  examinationId: string
  examinationName: string
  studentId: string
  studentName?: string
  admissionNumber?: string
  examinationNumber: string
  status: 'ACTIVE' | 'CANCELLED'
  issuedVia: 'AUTO_PAYMENT' | 'MANUAL_OVERRIDE'
  issuedAt: string
  overrideReason?: string
  reviewRequired: boolean
  reviewReason?: string
}

export interface Evaluation {
  issued: number
  notCleared: number
  alreadyIssued: number
  withoutRule: number
}

// ---------------------------------------------------------------- Phase 5: grading, assessments, results

export type Decimal = number | string

export interface GradeBand {
  minimumPercentage?: Decimal | null
  maximumPercentage?: Decimal | null
  grade: string
  points?: Decimal | null
  remarks?: string | null
}

export interface DivisionBand {
  division: string
  minimumPoints: Decimal
  maximumPoints: Decimal
}

export interface GradingSystem {
  id: string
  levelId: string
  levelCode?: string
  levelName?: string
  name: string
  gradingType: 'PERCENTAGE' | 'COMPETENCY'
  bestNSubjects?: number | null
  usesPositions: boolean
  lowerPointsBetter: boolean
  grades: GradeBand[]
  divisions: DivisionBand[]
}

export interface AssessmentTypeInfo {
  id: string
  code: string
  name: string
  defaultWeight?: Decimal | null
  mainExamination: boolean
  levelWeights: { levelId: string; levelName: string; weight?: Decimal | null; effectiveWeight?: Decimal | null }[]
}

export interface TeachingSubject {
  classSubjectId: string
  classId: string
  className?: string
  subjectId: string
  subjectCode: string
  subjectName: string
  teacherName?: string
  mine: boolean
}

export type AssessmentStatus = 'DRAFT' | 'PUBLISHED' | 'CLOSED'
export type MarkStatus = 'DRAFT' | 'SUBMITTED' | 'ABSENT' | 'EXEMPT'

export interface Assessment {
  id: string
  classSubjectId: string
  classId?: string
  className?: string
  subjectId?: string
  subjectName?: string
  termId: string
  assessmentTypeId: string
  typeCode: string
  typeName: string
  examinationId?: string
  title: string
  instructions?: string
  attachmentName?: string
  assessmentDate?: string
  dueDate?: string
  maximumMarks: Decimal
  weightPercentage?: Decimal
  status: AssessmentStatus
  acceptsSubmissions: boolean
  marksSubmitted: boolean
  marksSubmittedAt?: string
  marksEntered: number
  submissions: number
  createdAt: string
}

export interface AssessmentInput {
  classSubjectId: string
  termId: string
  assessmentTypeId: string
  title: string
  instructions?: string
  assessmentDate?: string
  dueDate?: string
  maximumMarks: number
  weightPercentage?: number
  acceptsSubmissions: boolean
}

export interface MarkRow {
  studentId: string
  admissionNumber?: string
  studentName?: string
  examinationNumber?: string
  eligible: boolean
  status?: MarkStatus
  marks?: Decimal
  competencyGrade?: string
  comment?: string
  submissionName?: string
  turnedInAt?: string
}

export interface MarkSheet {
  assessment: Assessment
  gradingType: 'PERCENTAGE' | 'COMPETENCY'
  competencyGrades: string[]
  editable: boolean
  lockReason?: 'VIEW_ONLY' | 'SUBMITTED' | 'RESULTS_PUBLISHED'
  rows: MarkRow[]
}

export interface MarkEntry {
  studentId: string
  status: 'DRAFT' | 'ABSENT' | 'EXEMPT'
  marks?: number | null
  competencyGrade?: string | null
  comment?: string | null
}

export interface ExaminationSubject {
  id: string
  subjectId: string
  subjectCode?: string
  subjectName?: string
  maximumMarks: Decimal
  passMarks?: Decimal
  papers: number
}

export interface Sitting {
  id: string
  examinationSubjectId: string
  subjectId: string
  subjectName?: string
  classId: string
  className?: string
  date: string
  startTime: string
  endTime: string
  classroomId?: string
  classroomName?: string
}

export interface PapersResult {
  created: number
  existing: number
  classesWithoutSubject: number
}

export type ResultsStatus = 'NONE' | 'DRAFT' | 'APPROVED' | 'REJECTED' | 'PUBLISHED' | 'MIXED'

export interface ClassResults {
  classId: string
  className: string
  gradeLevelName?: string
  students: number
  status: ResultsStatus
  average?: Decimal
  rejectionReason?: string
  approvedAt?: string
  papersSubmitted: number
  papers: number
}

export interface ResultsOverview {
  examinationId: string
  examinationName: string
  examinationStatus: ExaminationStatus
  canCompute: boolean
  canPublish: boolean
  classes: ClassResults[]
}

export interface Computation {
  students: number
  subjectResults: number
  reportCards: number
  classes: number
  warnings: string[]
}

export interface BroadsheetCell {
  percentage?: Decimal
  grade?: string
  points?: Decimal
  position?: number
}

export interface BroadsheetRow {
  studentId: string
  reportCardId: string
  admissionNumber?: string
  studentName?: string
  cells: Record<string, BroadsheetCell>
  average?: Decimal
  grade?: string
  totalPoints?: Decimal
  division?: string
  position?: number
  gradeLevelPosition?: number
  status: ResultsStatus
}

export interface Broadsheet {
  examinationId: string
  examinationName: string
  classId: string
  className: string
  gradingType: 'PERCENTAGE' | 'COMPETENCY'
  status: ResultsStatus
  subjects: { subjectId: string; code: string; name: string }[]
  rows: BroadsheetRow[]
  gradeCounts: Record<string, number>
  divisionCounts: Record<string, number>
  classAverage?: Decimal
}

export type CommentType = 'CLASS_TEACHER' | 'HEAD_TEACHER' | 'SUBJECT_TEACHER'

export interface ReportCard {
  id: string
  studentId: string
  admissionNumber?: string
  studentName?: string
  examinationId: string
  examinationName: string
  termName: string
  className?: string
  gradeLevelName?: string
  gradingType: 'PERCENTAGE' | 'COMPETENCY'
  status: ResultsStatus
  average?: Decimal
  grade?: string
  totalPoints?: Decimal
  division?: string
  subjects: number
  classPosition?: number
  classSize?: number
  gradeLevelPosition?: number
  gradeLevelSize?: number
  daysPresent: number
  daysAbsent: number
  publishedAt?: string
  subjectLines: { subjectId: string; subjectCode?: string; subjectName?: string; percentage?: Decimal; grade?: string; points?: Decimal; remarks?: string; position?: number; teacherComment?: string }[]
  comments: { type: CommentType; subjectId?: string; text: string }[]
  gradingKey: GradeBand[]
}

export interface StudentAssignment {
  assessmentId: string
  subjectName: string
  typeName: string
  title: string
  instructions?: string
  attachmentName?: string
  assessmentDate?: string
  dueDate?: string
  maximumMarks: Decimal
  open: boolean
  submissionName?: string
  turnedInAt?: string
  marks?: Decimal
  competencyGrade?: string
  markStatus?: MarkStatus
  teacherComment?: string
}
