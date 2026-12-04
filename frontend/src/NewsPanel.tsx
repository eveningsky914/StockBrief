import type { Article, NewsFilter, Page, Source, Stock } from './api'

interface Props {
  draft: NewsFilter
  setDraft: (draft: NewsFilter) => void
  apply: (draft: NewsFilter) => void
  reset: () => void
  stocks: Stock[]
  sources: Source[]
  news: Page | null
  error: string
  loading: boolean
  page: number
  busy: boolean
  setPage: (page: number) => void
  onBookmark: (article: Article) => void
  onView: (id: number) => void
}

const publishedTime = new Intl.DateTimeFormat('ko-KR', {
  dateStyle: 'medium', timeStyle: 'short', timeZone: 'UTC',
})

export function NewsPanel(props: Props) {
  const { draft, setDraft, apply, reset, stocks, sources, news, error, loading, page, busy } = props
  function update<K extends keyof NewsFilter>(key: K, value: NewsFilter[K]) {
    setDraft({ ...draft, [key]: value })
  }

  return (
    <section className="panel">
      <h2 className="text-lg font-semibold">뉴스</h2>
      <form className="mt-4 space-y-3" onSubmit={(event) => { event.preventDefault(); apply(draft) }}>
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
          <label className="field">키워드<input className="control" maxLength={250} value={draft.q}
            placeholder="제목 또는 요약" onChange={(event) => update('q', event.target.value)} /></label>
          <label className="field">본문에 언급된 심볼<input className="control" maxLength={16}
            pattern="[a-zA-Z0-9]+" value={draft.ticker} placeholder="예: NVDA"
            onChange={(event) => update('ticker', event.target.value)} /></label>
          <label className="field">연결된 종목
            <select className="control" value={draft.stockId} onChange={(event) => update('stockId', event.target.value)}>
              <option value="">전체 종목</option>
              {stocks.map((stock) => <option key={stock.id} value={stock.id}>{stock.symbol} · {stock.name}</option>)}
            </select>
          </label>
          <label className="field">언론사
            <select className="control" value={draft.sourceId} onChange={(event) => update('sourceId', event.target.value)}>
              <option value="">전체 언론사</option>
              {sources.map((source) => <option key={source.id} value={source.id}>{source.name}</option>)}
            </select>
          </label>
          <label className="field">시작일 (UTC)<input className="control" type="date" max={draft.to || undefined}
            value={draft.from} onChange={(event) => update('from', event.target.value)} /></label>
          <label className="field">종료일 (UTC)<input className="control" type="date" min={draft.from || undefined}
            value={draft.to} onChange={(event) => update('to', event.target.value)} /></label>
          <label className="field">정렬
            <select className="control" value={draft.sort}
              onChange={(event) => update('sort', event.target.value === 'POPULAR' ? 'POPULAR' : 'LATEST')}>
              <option value="LATEST">최신순</option>
              <option value="POPULAR">인기순</option>
            </select>
          </label>
          <div className="flex flex-wrap items-end gap-4 pb-2 text-sm sm:col-span-2">
            <label className="flex items-center gap-2"><input type="checkbox" checked={draft.watched}
              onChange={(event) => update('watched', event.target.checked)} />관심 종목만</label>
            <label className="flex items-center gap-2"><input type="checkbox" checked={draft.bookmarked}
              onChange={(event) => update('bookmarked', event.target.checked)} />즐겨찾기만</label>
          </div>
        </div>
        <div className="flex gap-2">
          <button type="submit" className="button button-primary">검색</button>
          <button type="button" className="button" onClick={reset}>초기화</button>
        </div>
      </form>
      <div className="mt-5 border-t border-slate-200" aria-busy={loading}>
        {loading && <p role="status" className="pt-4 text-sm text-slate-600">뉴스를 불러오는 중입니다.</p>}
        {!loading && error && <p role="alert" className="pt-4 text-sm text-red-800">{error}</p>}
        {!loading && !error && news && (
          <>
            {news.items.length === 0 && <p className="pt-4 text-sm text-slate-600">조건에 맞는 뉴스가 없습니다.</p>}
            <ul className="divide-y divide-slate-200">
              {news.items.map((article) => (
                <li className="space-y-2 py-4" key={article.id}>
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <p className="text-sm text-slate-600">
                      {article.source} · {publishedTime.format(new Date(article.publishedAt + 'Z'))} UTC
                    </p>
                    <button className="button" disabled={busy} aria-pressed={article.bookmarked}
                      onClick={() => props.onBookmark(article)}>
                      {article.bookmarked ? '즐겨찾기 해제' : '즐겨찾기 추가'}
                    </button>
                  </div>
                  <h3 className="font-semibold">
                    <a className="text-sky-800 underline-offset-2 hover:underline" href={article.originalUrl}
                      target="_blank" rel="noopener noreferrer" onClick={() => props.onView(article.id)}>{article.title}</a>
                  </h3>
                  {article.summary && <p className="text-sm text-slate-700">{article.summary}</p>}
                  <p className="text-sm text-slate-600">
                    {article.mock ? '가상 기사 · ' : ''}{article.symbols.length ? article.symbols.join(', ') + ' · ' : ''}
                    조회 {article.views.toLocaleString('ko-KR')}
                  </p>
                </li>
              ))}
            </ul>
            {(page > 0 || news.hasMore) && (
              <div className="mt-3 flex items-center gap-3 text-sm">
                <button className="button" disabled={page === 0} onClick={() => props.setPage(page - 1)}>이전</button>
                <span>{page + 1} 페이지</span>
                <button className="button" disabled={!news.hasMore} onClick={() => props.setPage(page + 1)}>다음</button>
              </div>
            )}
          </>
        )}
      </div>
    </section>
  )
}
