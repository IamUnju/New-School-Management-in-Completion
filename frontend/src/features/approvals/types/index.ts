export interface ApprovalAction {
  userName?: string
  action: string
  comment?: string
  at: string
}

export interface ApprovalRequest {
  id: string
  workflowName: string
  workflowDescription?: string
  entityType: string
  entityId: string
  summary?: string
  amount?: number | string
  status: 'PENDING' | 'APPROVED' | 'REJECTED' | 'CANCELLED'
  currentStep: number
  steps: number
  waitingFor?: string
  requestedBy?: string
  createdAt: string
  decidedBy?: string
  decidedAt?: string
  canDecide: boolean
  actions: ApprovalAction[]
}

export interface Workflow {
  id: string
  name: string
  moduleName: string
  description?: string
  allowSelfApproval: boolean
  active: boolean
  steps: { stepNumber: number; roleId: string; roleName: string }[]
}

export interface Role {
  id: string
  name: string
}
