import { apiDelete, apiGet, apiGetPage, apiPost, apiPut, axiosClient } from '@/core/api/axiosClient'
import { endpoints } from '@/core/api/endpoints'
import type { ApiResponse, PageResponse } from '@/core/api/types'
import type {
  AttendanceRegister, AttendanceSummary, Contract, ContractType, Department, Employee, EmployeeDocument, EmployeeFilter, EmployeeInput,
  EmploymentStatus, ExpiringContract, LeaveBalance, LeaveRequest, LeaveStatus, LeaveType, MyLeave, Position, Qualification,
  StaffAttendanceStatus, TeacherProfile,
} from '../types'

const h = endpoints.hr

export const hrApi = {
  employees: (filter: EmployeeFilter) => apiGetPage<PageResponse<Employee>>(h.employees, { params: filter }),
  employee: (id: string) => apiGet<Employee>(h.employee(id)),
  create: (body: EmployeeInput) => apiPost<Employee>(h.employees, body),
  update: (id: string, body: EmployeeInput) => apiPut<Employee>(h.employee(id), body),
  setStatus: (id: string, status: EmploymentStatus) => apiPost<Employee>(`${h.employee(id)}/status`, { status }),
  setTeacher: (id: string, body: TeacherProfile) => apiPut<Employee>(`${h.employee(id)}/teacher-profile`, body),
  removeTeacher: async (id: string) =>
    (await axiosClient.delete<ApiResponse<Employee>>(`${h.employee(id)}/teacher-profile`)).data.data,
  createLogin: (id: string, body: { username: string; password: string }) => apiPost<Employee>(`${h.employee(id)}/login`, body),
  departments: () => apiGet<Department[]>(h.departments),
  createDepartment: (name: string) => apiPost<Department>(h.departments, { name }),
  defaultDepartments: () => apiPost<Department[]>(`${h.departments}/defaults`),
  renameDepartment: (id: string, name: string) => apiPut<Department>(h.department(id), { name }),
  positions: () => apiGet<Position[]>(h.positions),
  createPosition: (body: { name: string; departmentId?: string }) => apiPost<Position>(h.positions, body),
  updatePosition: (id: string, body: { name: string; departmentId?: string }) => apiPut<Position>(h.position(id), body),
}

const multipart = { headers: { 'Content-Type': 'multipart/form-data' } }

async function blob(url: string): Promise<Blob> {
  return (await axiosClient.get<Blob>(url, { responseType: 'blob' })).data
}

export const hrRecordsApi = {
  contracts: (id: string) => apiGet<Contract[]>(`${h.employee(id)}/contracts`),
  addContract: (id: string, body: { type: ContractType; startDate: string; endDate?: string; basicSalary: number; notes?: string }) =>
    apiPost<Contract>(`${h.employee(id)}/contracts`, body),
  endContract: (id: string, contractId: string, body: { endDate?: string; terminated: boolean }) =>
    apiPost<Contract>(`${h.employee(id)}/contracts/${contractId}/end`, body),
  expiring: () => apiGet<ExpiringContract[]>(h.expiringContracts),
  qualifications: (id: string) => apiGet<Qualification[]>(`${h.employee(id)}/qualifications`),
  addQualification: (id: string, body: { name: string; level?: string; institution?: string; completionYear?: number }) =>
    apiPost<Qualification>(`${h.employee(id)}/qualifications`, body),
  deleteQualification: (id: string, qid: string) => apiDelete(`${h.employee(id)}/qualifications/${qid}`),
  documents: (id: string) => apiGet<EmployeeDocument[]>(`${h.employee(id)}/documents`),
  upload: (id: string, documentType: string, file: File) => {
    const form = new FormData()
    form.append('file', file)
    return apiPost<EmployeeDocument>(`${h.employee(id)}/documents`, form, { ...multipart, params: { documentType } })
  },
  download: (id: string, documentId: string) => blob(`${h.employee(id)}/documents/${documentId}`),
  deleteDocument: (id: string, documentId: string) => apiDelete(`${h.employee(id)}/documents/${documentId}`),
  register: (date: string) => apiGet<AttendanceRegister>(h.attendance, { params: { date } }),
  saveRegister: (date: string, entries: { employeeId: string; status: StaffAttendanceStatus; checkIn?: string; checkOut?: string; remarks?: string }[]) =>
    apiPut<AttendanceRegister>(h.attendance, { date, entries }),
  summary: (from: string, to: string) => apiGet<AttendanceSummary>(`${h.attendance}/summary`, { params: { from, to } }),
  leaveTypes: () => apiGet<LeaveType[]>(h.leaveTypes),
  createLeaveType: (body: Omit<LeaveType, 'id'>) => apiPost<LeaveType>(h.leaveTypes, body),
  updateLeaveType: (id: string, body: Omit<LeaveType, 'id'>) => apiPut<LeaveType>(`${h.leaveTypes}/${id}`, body),
  leaveDefaults: () => apiPost<LeaveType[]>(`${h.leaveTypes}/defaults`),
  leaveRequests: (params: { status?: LeaveStatus; employeeId?: string; page?: number; size?: number }) =>
    apiGetPage<PageResponse<LeaveRequest>>(h.leaveRequests, { params }),
  requestLeave: (body: { employeeId?: string; leaveTypeId: string; startDate: string; endDate: string; reason?: string }) =>
    apiPost<LeaveRequest>(h.leaveRequests, body),
  approveLeave: (id: string, note?: string) => apiPost<LeaveRequest>(`${h.leaveRequests}/${id}/approve`, { note }),
  rejectLeave: (id: string, note: string) => apiPost<LeaveRequest>(`${h.leaveRequests}/${id}/reject`, { note }),
  cancelLeave: (id: string) => apiPost<LeaveRequest>(`${h.leaveRequests}/${id}/cancel`),
  balances: (id: string, year: number) => apiGet<LeaveBalance[]>(`${h.employee(id)}/leave-balances`, { params: { year } }),
  myLeave: (year: number) => apiGet<MyLeave>(h.myLeave, { params: { year } }),
}

/** Saves a downloaded Blob under a file name. */
export function saveFile(data: Blob, fileName: string) {
  const url = URL.createObjectURL(data)
  const a = document.createElement('a')
  a.href = url
  a.download = fileName
  a.click()
  setTimeout(() => URL.revokeObjectURL(url), 60_000)
}
