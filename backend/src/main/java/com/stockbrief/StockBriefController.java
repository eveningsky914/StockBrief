package com.stockbrief;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
class StockBriefController {
    private final PortfolioService portfolio;
    private final NewsQueries news;
    private final NewsCollector collector;
    private final StatisticsQueries statistics;
    private final Clock clock;

    StockBriefController(PortfolioService portfolio, NewsQueries news, NewsCollector collector,
                         StatisticsQueries statistics, Clock clock) {
        this.portfolio = portfolio;
        this.news = news;
        this.collector = collector;
        this.statistics = statistics;
        this.clock = clock;
    }

    @GetMapping("/stocks")
    List<PortfolioService.StockView> stocks(@RequestParam(defaultValue = "") String q) {
        check(q.length() <= 120, "Stock search accepts up to 120 characters");
        return portfolio.searchStocks(q);
    }

    @GetMapping("/watchlist")
    List<PortfolioService.StockView> watchlist() {
        return portfolio.listWatchlist();
    }

    @PutMapping("/watchlist/{stockId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void addStock(@PathVariable long stockId) {
        portfolio.addStock(stockId);
    }

    @DeleteMapping("/watchlist/{stockId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeStock(@PathVariable long stockId) {
        portfolio.removeStock(stockId);
    }

    @GetMapping("/news")
    NewsQueries.Page news(@RequestParam(defaultValue = "") String q,
                         @RequestParam(defaultValue = "") String ticker,
                         @RequestParam(required = false) Long stockId,
                         @RequestParam(required = false) Long sourceId,
                         @RequestParam(defaultValue = "false") boolean watched,
                         @RequestParam(defaultValue = "false") boolean bookmarked,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                         @RequestParam(defaultValue = "LATEST") NewsQueries.Sort sort,
                         @RequestParam(defaultValue = "0") int page) {
        check(q.length() <= 250, "News search accepts up to 250 characters");
        check(ticker.length() <= 16, "Ticker accepts up to 16 characters");
        check(page >= 0 && page <= 10_000, "Page must be between 0 and 10000");
        return news.search(new NewsQueries.Filter(q, ticker, stockId, sourceId, watched, bookmarked,
                new DateRange(from, to), sort, page));
    }

    @GetMapping("/sources")
    List<NewsQueries.Source> sources() {
        return news.sources();
    }

    @PostMapping("/news/refresh")
    NewsCollector.Result refresh() {
        return collector.refresh();
    }

    @PostMapping("/news/{id}/view")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void recordView(@PathVariable long id) {
        news.recordView(id);
    }

    @PutMapping("/bookmarks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void addBookmark(@PathVariable long id) {
        portfolio.addBookmark(id);
    }

    @DeleteMapping("/bookmarks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeBookmark(@PathVariable long id) {
        portfolio.removeBookmark(id);
    }

    @GetMapping("/stats")
    StatisticsQueries.Report stats(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "1") int minSourceArticles) {
        check(minSourceArticles >= 0, "Minimum articles must be nonnegative");
        LocalDate end = to == null ? LocalDate.now(clock) : to;
        LocalDate start = from == null ? end.minusDays(13) : from;
        return statistics.report(new DateRange(start, end), minSourceArticles);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
    }
}
