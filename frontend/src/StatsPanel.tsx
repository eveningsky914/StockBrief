import { useEffect, useState } from 'react'
import { errorText, get, queryString } from './api'
import type { Report } from './api'

const tables: { key: keyof Report; title: string; columns: [string, string][] }[] = [
  { key: 'periods', title: '기간별 보도량 비교', columns: [['period_key', '기간'], ['articles', '기사 수']] },
  { key: 'byDay', title: '일별 뉴스 수', columns: [['report_date', '날짜 (UTC)'], ['articles', '기사 수']] },
  { key: 'byStock', title: '종목별 뉴스 수', columns: [['symbol', '종목'], ['articles', '기사 수']] },
  { key: 'byIndustry', title: '산업군별 뉴스 수', columns: [['industry', '산업군'], ['articles', '기사 수']] },
  { key: 'latestWatched', title: '관심 종목별 최신 뉴스', columns: [['symbol', '종목'], ['title', '기사']] },
  { key: 'quietWatched', title: '뉴스가 없는 관심 종목', columns: [['symbol', '종목'], ['name', '회사명']] },
  { key: 'bySource', title: '언론사별 보도량', columns: [
    ['source', '언론사'], ['articles', '기사 수'], ['total_views', '조회 합계'], ['avg_views', '기사당 평균 조회'],
  ] },
  { key: 'topNewsByStock', title: '종목별 인기 뉴스 순위', columns: [
    ['symbol', '종목'], ['popularity_rank', '순위'], ['title', '기사'], ['views', '조회 수'],
  ] },
]

function format(key: string, value: string | number | null) {
  if (key === 'period_key') return value === 'current' ? '선택 기간' : '직전 동일 길이 기간'
  if (typeof value === 'number') return value.toLocaleString('ko-KR', { maximumFractionDigits: 1 })
  return value ?? '—'
}

export function StatsPanel({ revision }: { revision: number }) {
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const [minimum, setMinimum] = useState('1')
  const [query, setQuery] = useState('')
  const [result, setResult] = useState<Report | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    const controller = new AbortController()
    const signal = controller.signal
    void get<Report>('/stats?' + query, signal)
      .then((data) => {
        setResult(data)
        setError('')
      })
      .catch((failure: unknown) => { if (!signal.aborted) setError(errorText(failure)) })
      .finally(() => { if (!signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [query, revision])

  return (
    <section className="space-y-5">
      <div className="panel">
        <h2 className="text-lg font-semibold">뉴스 통계</h2>
        <p className="mt-1 text-sm text-slate-600">기본 기간은 오늘을 포함한 최근 14일입니다.</p>
        <form className="mt-4 flex flex-wrap items-end gap-3" onSubmit={(event) => {
          event.preventDefault()
          const next = queryString({ from, to, minSourceArticles: minimum })
          if (next !== query) {
            setLoading(true)
            setQuery(next)
          }
        }}>
          <label className="field">시작일 (UTC)<input type="date" className="control" value={from}
            max={to || undefined} onChange={(event) => setFrom(event.target.value)} /></label>
          <label className="field">종료일 (UTC)<input type="date" className="control" value={to}
            min={from || undefined} onChange={(event) => setTo(event.target.value)} /></label>
          <label className="field">언론사 최소 기사 수<input type="number" min="0" max="2147483647"
            className="control" value={minimum} onChange={(event) => setMinimum(event.target.value)} /></label>
          <button className="button button-primary" type="submit">통계 조회</button>
        </form>
      </div>
      {loading && <p role="status" className="text-sm text-slate-600">통계를 불러오는 중입니다.</p>}
      {!loading && error && <p role="alert" className="text-sm text-red-800">{error}</p>}
      {!loading && !error && result && (
        <div className="grid items-start gap-5 lg:grid-cols-2">
          {tables.map(({ key, title, columns }) => (
            <section
              className={key === 'topNewsByStock' || key === 'bySource' ? 'panel overflow-x-auto lg:col-span-2'
                : 'panel overflow-x-auto'}
              key={key}
            >
              <h3 className="mb-3 font-semibold">{title}</h3>
              {result[key].length === 0 ? (
                <p className="text-sm text-slate-600">해당하는 데이터가 없습니다.</p>
              ) : (
                <table className="w-full border-collapse text-left text-sm">
                  <thead className="bg-slate-100">
                    <tr>{columns.map(([column, label]) => <th key={column} scope="col" className="p-2">{label}</th>)}</tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {result[key].map((row) => (
                      <tr key={[row[columns[0][0]], row.article_id, row.source_id].join(':')}>
                        {columns.map(([column]) => <td key={column} className="p-2">{format(column, row[column])}</td>)}
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
            </section>
          ))}
        </div>
      )}
    </section>
  )
}
