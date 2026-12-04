export interface Stock {
  id: number
  symbol: string
  name: string
  industry: string
}

export interface Source {
  id: number
  name: string
  homepageUrl: string | null
}

export interface Article {
  id: number
  title: string
  summary: string | null
  originalUrl: string
  publishedAt: string
  source: string
  mock: boolean
  views: number
  bookmarked: boolean
  symbols: string[]
}

export interface NewsFilter {
  q: string
  ticker: string
  stockId: string
  sourceId: string
  from: string
  to: string
  watched: boolean
  bookmarked: boolean
  sort: 'LATEST' | 'POPULAR'
}

export interface Page {
  items: Article[]
  hasMore: boolean
}

export interface RefreshResult {
  received: number
  inserted: number
  duplicates: number
}

type StatRow = Record<string, number | string | null>

export interface Report {
  byStock: StatRow[]
  byIndustry: StatRow[]
  byDay: StatRow[]
  topNewsByStock: StatRow[]
  latestWatched: StatRow[]
  quietWatched: StatRow[]
  bySource: StatRow[]
  periods: StatRow[]
}

export function queryString(values: Record<string, string | boolean | number>) {
  const params = new URLSearchParams()
  Object.entries(values).forEach(([key, value]) => {
    if (value !== '' && value !== false) params.set(key, String(value))
  })
  return params.toString()
}

async function request(path: string, options?: RequestInit) {
  const response = await fetch('/api' + path, options)
  if (!response.ok) {
    const error = { 400: '입력한 검색 조건을 확인해 주세요.', 404: '요청한 데이터를 찾을 수 없습니다.' }
    const status = response.status
    throw new Error(status === 400 || status === 404
      ? error[status]
      : '서버 요청에 실패했습니다 (' + status + ').')
  }
  return response
}

export async function get<T>(path: string, signal?: AbortSignal): Promise<T> {
  return (await request(path, { signal })).json()
}

export async function change(path: string, method: 'PUT' | 'DELETE' | 'POST', keepalive = false) {
  await request(path, { method, keepalive })
}

export async function refreshNews(): Promise<RefreshResult> {
  return (await request('/news/refresh', { method: 'POST' })).json()
}

export function errorText(error: unknown) {
  return error instanceof Error ? error.message : '요청에 실패했습니다.'
}
