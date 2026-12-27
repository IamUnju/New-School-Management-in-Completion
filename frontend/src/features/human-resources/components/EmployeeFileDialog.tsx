import { useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Download, Plus, StopCircle, Trash2, Upload } from 'lucide-react'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Select } from '@/components/ui/select'
import { SimpleTable } from '@/components/ui/simple-table'
import { Tabs } from '@/components/ui/tabs'
import { Textarea } from '@/components/ui/textarea'
import { Dialog, DialogContent, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { FormDialog } from '@/components/forms/FormDialog'
import { FormField } from '@/components/forms/FormField'
import { problemMessage } from '@/core/api/axiosClient'
import { toast } from '@/core/hooks/useToast'
import { usePermissions } from '@/core/permissions/usePermissions'
import { Permissions } from '@/core/permissions/permissions'
import { formatDate, formatMoney } from '@/core/utils/format'
import { hrRecordsApi, saveFile } from '../api/hrApi'
import { useHrMutation, useHrQuery } from '../hooks/useHrQueries'
import { CONTRACT_TYPES, type ContractType, type Employee } from '../types'

type FileTab = 'contracts' | 'qualifications' | 'documents' | 'leave'

/** An employee's file: contracts, qualifications, documents and leave balances. */
export function EmployeeFileDialog({ employee, onClose }: { employee: Employee; onClose: () => void }) {
  const { t } = useTranslation()
  const [tab, setTab] = useState<FileTab>('contracts')
  return (
    <Dialog open onOpenChange={(o) => !o && onClose()}>
      <DialogContent className="max-h-[90svh] max-w-3xl overflow-y-auto">
        <DialogHeader>
          <DialogTitle>{employee.fullName} <span className="text-sm font-normal text-muted-foreground">{employee.employeeNumber}</span></DialogTitle>
        </DialogHeader>
        <Tabs items={(['contracts', 'qualifications', 'documents', 'leave'] as const).map((v) => ({ value: v, label: t(`hr.file.${v}`) }))}
              value={tab} onChange={setTab} />
        {tab === 'contracts' && <Contracts employeeId={employee.id} />}
        {tab === 'qualifications' && <Qualifications employeeId={employee.id} />}
        {tab === 'documents' && <Documents employeeId={employee.id} />}
        {tab === 'leave' && <Balances employeeId={employee.id} />}
      </DialogContent>
    </Dialog>
  )
}

function Contracts({ employeeId }: { employeeId: string }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.HR_MANAGE)
  const list = useHrQuery(['contracts', employeeId], () => hrRecordsApi.contracts(employeeId))
  const [adding, setAdding] = useState(false)
  const end = useHrMutation((id: string) => hrRecordsApi.endContract(employeeId, id, { terminated: false }), 'hr.contractEnded')
  return (
    <div className="grid gap-3">
      {manage && <Button className="justify-self-end" size="sm" onClick={() => setAdding(true)}><Plus /> {t('hr.addContract')}</Button>}
      <SimpleTable rows={list.data} loading={list.isLoading} rowKey={(c) => c.id} empty={t('hr.noContracts')}
        columns={[
          { key: 't', header: t('hr.contractType'), cell: (c) => <span className="font-medium">{t(`hr.contract.${c.type}`)}</span> },
          { key: 'd', header: t('hr.period'), cell: (c) => `${formatDate(c.startDate)} – ${c.endDate ? formatDate(c.endDate) : t('hr.open')}` },
          { key: 'b', header: t('hr.basicSalary'), className: 'text-right', cell: (c) => formatMoney(c.basicSalary) },
          { key: 's', header: t('students.fields.status'), cell: (c) => (
            <span className="flex flex-wrap gap-1">
              <Badge variant={c.status === 'ACTIVE' ? 'success' : 'outline'}>{t(`hr.contractStatus.${c.status}`)}</Badge>
              {c.expiresSoon && <Badge variant="destructive">{t('hr.expiresSoon')}</Badge>}
            </span>
          ) },
          { key: 'a', header: '', className: 'text-right', cell: (c) => manage && c.status === 'ACTIVE' && (
            <Button size="sm" variant="ghost" onClick={() => end.mutate(c.id)}><StopCircle /> {t('hr.endContract')}</Button>
          ) },
        ]} />
      {adding && <ContractDialog employeeId={employeeId} onClose={() => setAdding(false)} />}
    </div>
  )
}

function ContractDialog({ employeeId, onClose }: { employeeId: string; onClose: () => void }) {
  const { t } = useTranslation()
  const [type, setType] = useState<ContractType>('PERMANENT')
  const [start, setStart] = useState('')
  const [end, setEnd] = useState('')
  const [salary, setSalary] = useState('')
  const [notes, setNotes] = useState('')
  const save = useHrMutation(() => hrRecordsApi.addContract(employeeId, { type, startDate: start, endDate: end || undefined,
    basicSalary: Number(salary), notes: notes.trim() || undefined }))
  return (
    <FormDialog open onOpenChange={(o) => !o && onClose()} title={t('hr.addContract')} description={t('hr.contractHint')}
                pending={save.isPending} error={save.isError ? problemMessage(save.error, t('common.failed')) : null}
                onSubmit={async (e) => { e.preventDefault(); if (!start || salary === '') return; await save.mutateAsync(undefined); onClose() }}>
      <div className="grid gap-3 sm:grid-cols-2">
        <FormField id="ctType" label={t('hr.contractType')}>
          <Select id="ctType" value={type} onChange={(e) => setType(e.target.value as ContractType)}>
            {CONTRACT_TYPES.map((c) => <option key={c} value={c}>{t(`hr.contract.${c}`)}</option>)}
          </Select>
        </FormField>
        <FormField id="ctSalary" label={t('hr.basicSalary')}><Input id="ctSalary" type="number" min="0" value={salary} onChange={(e) => setSalary(e.target.value)} /></FormField>
        <FormField id="ctStart" label={t('finance.from')}><Input id="ctStart" type="date" value={start} onChange={(e) => setStart(e.target.value)} /></FormField>
        <FormField id="ctEnd" label={t('finance.to')} hint={type === 'PERMANENT' ? t('hr.endOptional') : undefined}>
          <Input id="ctEnd" type="date" value={end} onChange={(e) => setEnd(e.target.value)} />
        </FormField>
      </div>
      <FormField id="ctNotes" label={t('hr.notes')}><Textarea id="ctNotes" rows={2} value={notes} onChange={(e) => setNotes(e.target.value)} /></FormField>
    </FormDialog>
  )
}

function Qualifications({ employeeId }: { employeeId: string }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.HR_MANAGE)
  const list = useHrQuery(['qualifications', employeeId], () => hrRecordsApi.qualifications(employeeId))
  const [name, setName] = useState('')
  const [institution, setInstitution] = useState('')
  const [year, setYear] = useState('')
  const add = useHrMutation(() => hrRecordsApi.addQualification(employeeId, { name: name.trim(), institution: institution.trim() || undefined,
    completionYear: year ? Number(year) : undefined }))
  const remove = useHrMutation((id: string) => hrRecordsApi.deleteQualification(employeeId, id), 'common.deleted')
  return (
    <div className="grid gap-3">
      <SimpleTable rows={list.data} loading={list.isLoading} rowKey={(q) => q.id} empty={t('hr.noQualifications')}
        columns={[
          { key: 'n', header: t('hr.qualification'), cell: (q) => <span className="font-medium">{q.name}</span> },
          { key: 'i', header: t('hr.institution'), cell: (q) => q.institution ?? '—' },
          { key: 'y', header: t('hr.year'), cell: (q) => q.completionYear ?? '—' },
          { key: 'a', header: '', className: 'text-right', cell: (q) => manage && (
            <Button size="icon" variant="ghost" aria-label={t('common.delete')} onClick={() => remove.mutate(q.id)}><Trash2 /></Button>
          ) },
        ]} />
      {manage && (
        <form className="grid gap-2 sm:grid-cols-[2fr_2fr_6rem_auto]" onSubmit={async (e) => {
          e.preventDefault()
          if (!name.trim()) return
          await add.mutateAsync(undefined)
          setName(''); setInstitution(''); setYear('')
        }}>
          <Input aria-label={t('hr.qualification')} placeholder={t('hr.qualificationExample')} value={name} onChange={(e) => setName(e.target.value)} />
          <Input aria-label={t('hr.institution')} placeholder={t('hr.institution')} value={institution} onChange={(e) => setInstitution(e.target.value)} />
          <Input aria-label={t('hr.year')} type="number" placeholder={t('hr.year')} value={year} onChange={(e) => setYear(e.target.value)} />
          <Button type="submit" disabled={add.isPending}><Plus /> {t('common.add')}</Button>
        </form>
      )}
    </div>
  )
}

const DOCUMENT_TYPES = ['CONTRACT', 'CERTIFICATE', 'ID', 'CV', 'OTHER']

function Documents({ employeeId }: { employeeId: string }) {
  const { t } = useTranslation()
  const { can } = usePermissions()
  const manage = can(Permissions.HR_MANAGE)
  const list = useHrQuery(['documents', employeeId], () => hrRecordsApi.documents(employeeId))
  const [type, setType] = useState('CONTRACT')
  const input = useRef<HTMLInputElement>(null)
  const upload = useHrMutation((file: File) => hrRecordsApi.upload(employeeId, type, file), 'hr.uploaded')
  const remove = useHrMutation((id: string) => hrRecordsApi.deleteDocument(employeeId, id), 'common.deleted')
  const get = async (id: string, name?: string) => {
    try {
      saveFile(await hrRecordsApi.download(employeeId, id), name ?? 'document')
    } catch (error) {
      toast.error(problemMessage(error, t('common.failed')))
    }
  }
  return (
    <div className="grid gap-3">
      {manage && (
        <div className="flex flex-wrap items-center justify-end gap-2">
          <Select aria-label={t('hr.documentType')} className="w-40" value={type} onChange={(e) => setType(e.target.value)}>
            {DOCUMENT_TYPES.map((d) => <option key={d} value={d}>{t(`hr.docType.${d}`)}</option>)}
          </Select>
          <Button size="sm" disabled={upload.isPending} onClick={() => input.current?.click()}><Upload /> {t('hr.upload')}</Button>
          <input ref={input} type="file" className="hidden" accept=".pdf,.jpg,.jpeg,.png,.doc,.docx,.xlsx,.txt"
                 onChange={(e) => { const f = e.target.files?.[0]; if (f) upload.mutate(f); e.target.value = '' }} />
        </div>
      )}
      <SimpleTable rows={list.data} loading={list.isLoading} rowKey={(d) => d.id} empty={t('hr.noDocuments')}
        columns={[
          { key: 'n', header: t('hr.document'), cell: (d) => <button type="button" className="font-medium text-primary hover:underline" onClick={() => get(d.id, d.fileName)}>{d.fileName}</button> },
          { key: 't', header: t('hr.documentType'), cell: (d) => t(`hr.docType.${d.type}`, { defaultValue: d.type }) },
          { key: 'u', header: t('hr.uploadedAt'), cell: (d) => formatDate(d.uploadedAt) },
          { key: 'a', header: '', className: 'text-right', cell: (d) => (
            <span className="flex justify-end gap-1">
              <Button size="icon" variant="ghost" aria-label={t('marks.download')} onClick={() => get(d.id, d.fileName)}><Download /></Button>
              {manage && <Button size="icon" variant="ghost" aria-label={t('common.delete')} onClick={() => remove.mutate(d.id)}><Trash2 /></Button>}
            </span>
          ) },
        ]} />
    </div>
  )
}

function Balances({ employeeId }: { employeeId: string }) {
  const { t } = useTranslation()
  const year = new Date().getFullYear()
  const [selected, setSelected] = useState(year)
  const list = useHrQuery(['balances', employeeId, selected], () => hrRecordsApi.balances(employeeId, selected))
  return (
    <div className="grid gap-3">
      <Select aria-label={t('hr.year')} className="w-28 justify-self-end" value={String(selected)} onChange={(e) => setSelected(Number(e.target.value))}>
        {[year - 1, year, year + 1].map((y) => <option key={y} value={y}>{y}</option>)}
      </Select>
      <LeaveBalanceTable rows={list.data} loading={list.isLoading} />
    </div>
  )
}

export function LeaveBalanceTable({ rows, loading }: { rows?: import('../types').LeaveBalance[]; loading?: boolean }) {
  const { t } = useTranslation()
  return (
    <SimpleTable rows={rows} loading={loading} rowKey={(b) => b.leaveTypeId} empty={t('hr.leave.noTypes')}
      columns={[
        { key: 'n', header: t('hr.leave.type'), cell: (b) => <span className="font-medium">{b.leaveTypeName}{!b.paid && <Badge variant="outline" className="ml-1">{t('hr.leave.unpaid')}</Badge>}</span> },
        { key: 'e', header: t('hr.leave.entitlement'), className: 'text-right', cell: (b) => b.entitlement },
        { key: 't', header: t('hr.leave.taken'), className: 'text-right', cell: (b) => b.taken },
        { key: 'p', header: t('hr.leave.pending'), className: 'text-right', cell: (b) => b.pending },
        { key: 'r', header: t('hr.leave.remaining'), className: 'text-right font-semibold', cell: (b) => b.remaining },
      ]} />
  )
}
