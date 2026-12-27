/** Success envelope used by single-object endpoints (ApiResponse on the backend). */
export interface ApiResponse<T> {
  data: T
  message?: string
  timestamp: string
}

/** Paginated list shape (PageResponse on the backend). */
export interface PageResponse<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  first: boolean
  last: boolean
}

/** RFC 7807 error body (ProblemDetail on the backend). */
export interface ProblemDetail {
  type?: string
  title?: string
  status: number
  detail?: string
  code?: string
  errors?: Record<string, string>
}

export interface PageParams {
  page?: number
  size?: number
  sort?: string
}
