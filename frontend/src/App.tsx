import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { change, errorText, get, queryString, refreshNews } from './api'
import type { Article, NewsFilter, Page, Source, Stock } from './api'
import { NewsPanel } from './NewsPanel'
import { StatsPanel } from './StatsPanel'

const INITIAL_FILTER: NewsFilter = {
  q: '', ticker: '', stockId: '', sourceId: '', from: '', to: '',
  watched: false, bookmarked: false, sort: 'LATEST',
}

export function App() {
  const [tab, setTab] = useState<'news' | 'stats'>('news')
  const [revision, setRevision] = useState(0)
  const [stocks, setStocks] = useState<Stock[]>([])
  const [matches, setMatches] = useState<Stock[]>([])
  const [watchlist, setWatchlist] = useState<Stock[]>([])
  const [sources, setSources] = useState<Source[]>([])
  const [stockInput, setStockInput] = useState('')
  const [stockQuery, setStockQuery] = useState('')
  const [draft, setDraft] = useState(INITIAL_FILTER)
  const [filter, setFilter] = useState(INITIAL_FILTER)
  const [page, setPage] = useState(0)
  const [news, setNews] = useState<Page | null>(null)
  const [newsError, setNewsError] = useState('')
  const [loadingNews, setLoadingNews] = useState(true)
  const [catalogError, setCatalogError] = useState('')
  const [actionError, setActionError] = useState('')
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    const controller = new AbortController()
    const signal = controller.signal
    void Promise.all([
      get<Stock[]>('/stocks', signal),
      get<Stock[]>('/watchlist', signal),
      get<Source[]>('/sources', signal),
    ]).then(([stockList, watchList, sourceList]) => {
      setStocks(stockList)
      setWatchlist(watchList)
      setSources(sourceList)
      setCatalogError('')
    }).catch((error: unknown) => {
      if (!signal.aborted) setCatalogError(errorText(error))
    })
    return () => controller.abort()
  }, [revision])

  useEffect(() => {
    const controller = new AbortController()
    const signal = controller.signal
    void get<Stock[]>('/stocks?' + queryString({ q: stockQuery }), signal)
      .then(setMatches)
      .catch((error: unknown) => { if (!signal.aborted) setCatalogError(errorText(error)) })
    return () => controller.abort()
  }, [stockQuery])

  useEffect(() => {
    const controller = new AbortController()
    const signal = controller.signal
    void get<Page>('/news?' + queryString({ ...filter, page }), signal)
      .then((data) => {
        setNews(data)
        setNewsError('')
      })
      .catch((error: unknown) => { if (!signal.aborted) setNewsError(errorText(error)) })
      .finally(() => { if (!signal.aborted) setLoadingNews(false) })
    return () => controller.abort()
  }, [filter, page, revision])

  function apply(next: NewsFilter) {
    setLoadingNews(true)
    setDraft(next)
    setFilter({ ...next })
    setPage(0)
    setTab('news')
  }

  function stockSearch(event: FormEvent) {
    event.preventDefault()
    setStockQuery(stockInput.trim())
  }

  async function mutate(action: () => Promise<void>) {
    setBusy(true)
    setActionError('')
    setNotice('')
    try {
      await action()
      setRevision((value) => value + 1)
    } catch (error) {
      setActionError(errorText(error))
    } finally {
      setBusy(false)
    }
  }

  function collect() {
    return mutate(async () => {
      const result = await refreshNews()
      setNotice('수집 ' + result.received + '건 · 신규 ' + result.inserted + '건 · 중복 ' + result.duplicates + '건')
    })
  }

  function bookmark(article: Article) {
    return mutate(() => change('/bookmarks/' + article.id, article.bookmarked ? 'DELETE' : 'PUT'))
  }

  function watch(id: number, watched: boolean) {
    return mutate(() => change('/watchlist/' + id, watched ? 'DELETE' : 'PUT'))
  }

  const watchedIds = new Set(watchlist.map((stock) => stock.id))

  return (
    <div className="min-h-screen">
      <header className="border-b border-slate-800 bg-slate-950 text-white">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-4 px-5 py-5">
          <div>
            <h1 className="text-2xl font-semibold tracking-tight">StockBrief</h1>
            <p className="mt-1 text-sm text-slate-300">개인 관심 종목 뉴스</p>
          </div>
          <nav className="flex gap-2" aria-label="페이지">
            {([['news', '뉴스'], ['stats', '통계']] as const).map(([key, label]) => (
              <button key={key} type="button" aria-pressed={tab === key}
                className={tab === key ? 'button border-white bg-white text-slate-950'
                  : 'button border-slate-600 hover:bg-slate-800'}
                onClick={() => setTab(key)}>{label}</button>
            ))}
          </nav>
        </div>
      </header>
      <main className="mx-auto max-w-7xl space-y-5 px-5 py-6">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-sky-200 bg-sky-50 px-4 py-3 text-sm text-sky-950">
          <p><strong>모의 데이터</strong> · 기사와 언론사는 테스트용 가상 데이터입니다.</p>
          <button className="button bg-white" disabled={busy} onClick={() => void collect()}>뉴스 새로고침</button>
        </div>
        {notice && <p role="status" className="text-sm text-emerald-800">{notice}</p>}
        {(catalogError || actionError) && <p role="alert" className="text-sm text-red-800">{actionError || catalogError}</p>}
        {tab === 'news' ? (
          <div className="grid items-start gap-5 lg:grid-cols-[18rem_minmax(0,1fr)]">
            <aside className="space-y-5">
              <section className="panel">
                <h2 className="text-lg font-semibold">관심 종목</h2>
                <button className="button mt-3 w-full" aria-pressed={filter.watched}
                  onClick={() => apply({ ...filter, watched: !filter.watched, stockId: '' })}>
                  {filter.watched ? '전체 뉴스 보기' : '관심 종목 뉴스 보기'}
                </button>
                {watchlist.length === 0 && <p className="mt-3 text-sm text-slate-600">등록된 종목이 없습니다.</p>}
                <ul className="mt-2 divide-y divide-slate-100">
                  {watchlist.map((stock) => (
                    <li className="flex items-center justify-between gap-2 py-2" key={stock.id}>
                      <button className="cursor-pointer text-left text-sm hover:underline"
                        onClick={() => apply({ ...filter, stockId: String(stock.id), watched: false })}>
                        <strong className="block">{stock.symbol}</strong>{stock.name}
                      </button>
                      <button className="button" disabled={busy} aria-label={stock.symbol + ' 삭제'}
                        onClick={() => void watch(stock.id, true)}>삭제</button>
                    </li>
                  ))}
                </ul>
              </section>
              <section className="panel">
                <h2 className="text-lg font-semibold">종목 검색</h2>
                <form className="mt-3 flex gap-2" onSubmit={stockSearch}>
                  <input className="control" aria-label="종목명 또는 심볼" placeholder="종목명 또는 심볼"
                    maxLength={120} value={stockInput} onChange={(event) => setStockInput(event.target.value)} />
                  <button className="button shrink-0" type="submit">검색</button>
                </form>
                {matches.length === 0 && <p className="mt-3 text-sm text-slate-600">표시할 종목이 없습니다.</p>}
                <ul className="mt-2 divide-y divide-slate-100">
                  {matches.map((stock) => (
                    <li className="flex items-center justify-between gap-2 py-2" key={stock.id}>
                      <div className="text-sm"><strong className="block">{stock.symbol}</strong>{stock.name}</div>
                      <button className="button shrink-0" disabled={busy || watchedIds.has(stock.id)}
                        aria-label={stock.symbol + ' 추가'} onClick={() => void watch(stock.id, false)}>
                        {watchedIds.has(stock.id) ? '등록됨' : '추가'}
                      </button>
                    </li>
                  ))}
                </ul>
              </section>
            </aside>
            <NewsPanel draft={draft} setDraft={setDraft} apply={apply}
              reset={() => apply(INITIAL_FILTER)} stocks={stocks} sources={sources}
              news={news} error={newsError} loading={loadingNews} page={page} busy={busy}
              setPage={(next) => { setLoadingNews(true); setPage(next) }}
              onBookmark={(article) => void bookmark(article)}
              onView={(id) => {
                void change('/news/' + id + '/view', 'POST', true)
                  .then(() => setRevision((value) => value + 1))
                  .catch((error: unknown) => setActionError(errorText(error)))
              }} />
          </div>
        ) : <StatsPanel revision={revision} />}
      </main>
    </div>
  )
}
