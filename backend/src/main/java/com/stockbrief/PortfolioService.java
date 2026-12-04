package com.stockbrief;

import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class PortfolioService {
    private final UserRepository users;
    private final StockRepository stocks;
    private final WatchlistRepository watchlist;
    private final BookmarkRepository bookmarks;
    private final NewsArticleRepository articles;

    PortfolioService(UserRepository users, StockRepository stocks, WatchlistRepository watchlist,
                     BookmarkRepository bookmarks, NewsArticleRepository articles) {
        this.users = users;
        this.stocks = stocks;
        this.watchlist = watchlist;
        this.bookmarks = bookmarks;
        this.articles = articles;
    }

    record StockView(long id, String symbol, String name, String industry) {
        static StockView from(Stock stock) {
            return new StockView(stock.id, stock.symbol, stock.name, stock.industry.name);
        }
    }

    @Transactional(readOnly = true)
    List<StockView> searchStocks(String query) {
        return stocks.search(containsPattern(query)).stream().map(StockView::from).toList();
    }

    @Transactional(readOnly = true)
    List<StockView> listWatchlist() {
        return watchlist.listStocks(users.findByUsername(UserRepository.DEMO).id)
                .stream().map(StockView::from).toList();
    }

    @Transactional
    void addStock(long id) {
        User user = users.lockByUsername(UserRepository.DEMO);
        Stock stock = stocks.findById(id).orElseThrow(() -> missing("Stock"));
        if (!watchlist.existsByUserIdAndStockId(user.id, id)) {
            watchlist.save(new Watchlist(user, stock));
        }
    }

    @Transactional
    void removeStock(long id) {
        User user = users.lockByUsername(UserRepository.DEMO);
        watchlist.deleteByUserIdAndStockId(user.id, id);
    }

    @Transactional
    void addBookmark(long id) {
        User user = users.lockByUsername(UserRepository.DEMO);
        NewsArticle article = articles.findById(id).orElseThrow(() -> missing("News article"));
        if (!bookmarks.existsByUserIdAndArticleId(user.id, id)) {
            bookmarks.save(new Bookmark(user, article));
        }
    }

    @Transactional
    void removeBookmark(long id) {
        User user = users.lockByUsername(UserRepository.DEMO);
        bookmarks.deleteByUserIdAndArticleId(user.id, id);
    }

    static String containsPattern(String value) {
        return "%" + value.strip().toLowerCase(Locale.ROOT)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    static ResponseStatusException missing(String item) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, item + " not found");
    }
}
