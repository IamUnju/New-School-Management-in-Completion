import { apiGet, apiPost, apiPut, axiosClient } from '@/core/api/axiosClient'
import { endpoints } from '@/core/api/endpoints'
import type { CalculationType, ComponentType, EmployeePayroll, EmployeeSalary, Period, PayrollRecord, RunSummary, SalaryComponent, Statutory, Structure } from '../types'

const p = endpoints.payroll

async function blob(url: string): Promise<Blob> {
  return (await axiosClient.get<Blob>(url, { responseType: 'blob' })).data
}

export interface ComponentInput {
  code: string
  name: string
  type: ComponentType
  calculation: CalculationType
  taxable: boolean
  statutory: boolean
  sortOrder: number
  active: boolean
  rates: { effectiveFrom: string; effectiveTo?: string; lowerBound?: number; upperBound?: number; fixedAmount?: number; ratePercent?: number }[]
}

export const payrollApi = {
  defaults: () => apiPost<SalaryComponent[]>(p.defaults),
  components: () => apiGet<SalaryComponent[]>(p.components),
  createComponent: (body: ComponentInput) => apiPost<SalaryComponent>(p.components, body),
  updateComponent: (id: string, body: ComponentInput) => apiPut<SalaryComponent>(`${p.components}/${id}`, body),
  structures: () => apiGet<Structure[]>(p.structures),
  createStructure: (body: { name: string; description?: string; active: boolean; components: { componentId: string; defaultAmount?: number }[] }) =>
    apiPost<Structure>(p.structures, body),
  updateStructure: (id: string, body: { name: string; description?: string; active: boolean; components: { componentId: string; defaultAmount?: number }[] }) =>
    apiPut<Structure>(`${p.structures}/${id}`, body),
  employees: () => apiGet<EmployeeSalary[]>(p.employees),
  employee: (id: string) => apiGet<EmployeePayroll>(`${p.employees}/${id}`),
  assign: (id: string, body: { structureId: string; basicSalary: number; effectiveFrom: string }) =>
    apiPost<EmployeePayroll>(`${p.employees}/${id}/assignments`, body),
  addComponent: (id: string, body: { componentId: string; amount?: number; effectiveFrom: string; effectiveTo?: string; note?: string }) =>
    apiPost<EmployeePayroll>(`${p.employees}/${id}/components`, body),
  endComponent: (id: string, componentRowId: string, endDate: string) =>
    apiPost<EmployeePayroll>(`${p.employees}/${id}/components/${componentRowId}/end`, { endDate }),
  periods: () => apiGet<Period[]>(p.periods),
  createPeriod: (body: { year: number; month: number; workingDays?: number }) => apiPost<Period>(p.periods, body),
  setWorkingDays: (id: string, workingDays: number) => apiPut<Period>(`${p.periods}/${id}/working-days`, { workingDays }),
  createRun: (periodId: string) => apiPost<RunSummary>(`${p.periods}/${periodId}/runs`),
  calculate: (id: string) => apiPost<{ run: RunSummary; warnings: string[] }>(`${p.run(id)}/calculate`),
  approve: (id: string) => apiPost<RunSummary>(`${p.run(id)}/approve`),
  reopen: (id: string) => apiPost<RunSummary>(`${p.run(id)}/reopen`),
  pay: (id: string, body: { paymentDate: string; reference?: string }) => apiPost<RunSummary>(`${p.run(id)}/pay`, body),
  cancel: (id: string, reason?: string) => apiPost<RunSummary>(`${p.run(id)}/cancel`, { reason }),
  records: (id: string) => apiGet<PayrollRecord[]>(`${p.run(id)}/records`),
  statutory: (id: string) => apiGet<Statutory>(`${p.run(id)}/statutory`),
  payslip: (recordId: string) => blob(`${p.record(recordId)}/payslip`),
  payslips: (id: string) => blob(`${p.run(id)}/payslips`),
  bankFile: (id: string) => blob(`${p.run(id)}/bank-file`),
  statutoryCsv: (id: string) => blob(`${p.run(id)}/statutory.csv`),
}
