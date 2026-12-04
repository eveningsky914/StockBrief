package com.stockbrief;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class StockBriefIntegrationTest {
    private static final Instant NOW = Instant.parse("2026-06-18T12:00:00Z");

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired NewsIngestion ingestion;
    @Autowired Clock clock;

    @TestConfiguration
    static class FixtureClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Test
    @Transactional
    void findsStocksAndManagesWatchlistIdempotently() throws Exception {
        long cat = idOf("CAT");
        mvc.perform(get("/api/stocks").param("q", "caterpillar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].symbol").value("CAT"));
        mvc.perform(get("/api/stocks").param("q", "%"))
                .andExpect(jsonPath("$", empty()));
        for (int retry = 0; retry < 2; retry++) {
            mvc.perform(put("/api/watchlist/{id}", cat)).andExpect(status().isNoContent());
        }
        mvc.perform(get("/api/watchlist"))
                .andExpect(jsonPath("$[*].symbol", contains("BNTX", "CAT", "MSFT", "NVDA")));
        mvc.perform(get("/api/news").param("watched", "true").param("stockId", String.valueOf(cat)))
                .andExpect(jsonPath("$.items", not(empty())))
                .andExpect(jsonPath("$.items[0].symbols", hasItem("CAT")));
        mvc.perform(delete("/api/watchlist/{id}", cat)).andExpect(status().isNoContent());
        mvc.perform(get("/api/watchlist")).andExpect(jsonPath("$[*].symbol", not(hasItem("CAT"))));
        mvc.perform(put("/api/watchlist/{id}", Long.MAX_VALUE)).andExpect(status().isNotFound());
    }

    @Test
    void filtersNewsByTextTickerSourceStockDateAndPage() throws Exception {
        mvc.perform(get("/api/news").param("q", "accelerator").param("ticker", "nvda")
                        .param("stockId", String.valueOf(idOf("AMD")))
                        .param("from", "2026-06-05").param("to", "2026-06-18"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", not(empty())))
                .andExpect(jsonPath("$.items[0].symbols", contains("AMD", "NVDA")))
                .andExpect(jsonPath("$.items[0].mock").value(true))
                .andExpect(jsonPath("$.items[0].originalUrl", startsWith("https://example.com/")));
        mvc.perform(get("/api/news").param("ticker", "NVD"))
                .andExpect(jsonPath("$.items", empty()));
        mvc.perform(get("/api/news").param("ticker", ".*")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/news").param("q", "%")).andExpect(jsonPath("$.items", empty()));
        mvc.perform(get("/api/news").param("from", "2026-06-19").param("to", "2026-06-18"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/news").param("from", "2026-06-18").param("to", "2026-06-18"))
                .andExpect(jsonPath("$.items", hasSize(3)))
                .andExpect(jsonPath("$.items[0].publishedAt", startsWith("2026-06-18T10:00")));
        mvc.perform(get("/api/news").param("sort", "POPULAR").param("page", "1"))
                .andExpect(jsonPath("$.items", hasSize(20))).andExpect(jsonPath("$.hasMore").value(true));

        long sourceId = jdbc.queryForObject("SELECT id FROM news_source WHERE code = 'DEMO_TECH'", Long.class);
        mvc.perform(get("/api/sources")).andExpect(jsonPath("$", hasSize(3)));
        mvc.perform(get("/api/news").param("sourceId", String.valueOf(sourceId)))
                .andExpect(jsonPath("$.items", not(empty())))
                .andExpect(jsonPath("$.items[*].source", everyItem(is("Tech Ledger (Mock)"))));
    }

    @Test
    void bookmarksArticleAndRecordsViews() throws Exception {
        long article = jdbc.queryForObject("SELECT MIN(id) FROM news_article", Long.class);
        int before = jdbc.queryForObject("SELECT view_count FROM news_article WHERE id = ?", Integer.class, article);
        mvc.perform(get("/api/news").param("bookmarked", "true")).andExpect(jsonPath("$.items", empty()));
        try {
            for (int retry = 0; retry < 2; retry++) {
                mvc.perform(put("/api/bookmarks/{id}", article)).andExpect(status().isNoContent());
            }
            mvc.perform(post("/api/news/{id}/view", article)).andExpect(status().isNoContent());
            mvc.perform(get("/api/news").param("bookmarked", "true"))
                    .andExpect(jsonPath("$.items", hasSize(1)))
                    .andExpect(jsonPath("$.items[0].bookmarked").value(true))
                    .andExpect(jsonPath("$.items[0].views").value(before + 1));
            mvc.perform(delete("/api/bookmarks/{id}", article)).andExpect(status().isNoContent());
            mvc.perform(get("/api/news").param("bookmarked", "true")).andExpect(jsonPath("$.items", empty()));
            mvc.perform(post("/api/news/{id}/view", Long.MAX_VALUE)).andExpect(status().isNotFound());
        } finally {
            jdbc.update("DELETE FROM bookmark WHERE article_id = ?", article);
            jdbc.update("UPDATE news_article SET view_count = ? WHERE id = ?", before, article);
        }
    }

    @Test
    void reportsCountsRankingsAndPreviousPeriod() throws Exception {
        mvc.perform(get("/api/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periods[?(@.period_key == 'current')].articles", contains(42)))
                .andExpect(jsonPath("$.periods[?(@.period_key == 'previous')].articles", contains(42)))
                .andExpect(jsonPath("$.byDay", hasSize(14)))
                .andExpect(jsonPath("$.byDay[*].articles", everyItem(is(3))))
                .andExpect(jsonPath("$.byStock", hasSize(9)))
                .andExpect(jsonPath("$.byStock[?(@.symbol == 'BNTX')].articles", contains(0)))
                .andExpect(jsonPath("$.byIndustry[?(@.industry == 'Technology')].articles", contains(25)))
                .andExpect(jsonPath("$.topNewsByStock[?(@.symbol == 'NVDA')].popularity_rank", hasItem(1)))
                .andExpect(jsonPath("$.latestWatched[*].symbol", contains("MSFT", "NVDA")))
                .andExpect(jsonPath("$.quietWatched[*].symbol", contains("BNTX")))
                .andExpect(jsonPath("$.bySource", hasSize(3)))
                .andExpect(jsonPath("$.bySource[0].avg_views").isNumber());
        mvc.perform(get("/api/stats").param("minSourceArticles", "84"))
                .andExpect(jsonPath("$.bySource", empty()));
        mvc.perform(get("/api/stats").param("from", "2026-05-01").param("to", "2026-05-03")
                        .param("minSourceArticles", "0"))
                .andExpect(jsonPath("$.quietWatched", hasSize(3)))
                .andExpect(jsonPath("$.bySource[*].articles", everyItem(is(0))))
                .andExpect(jsonPath("$.byDay", hasSize(3)))
                .andExpect(jsonPath("$.byDay[*].articles", everyItem(is(0))));
    }

    @Test
    void refreshesWithoutDuplicatingRowsEvenAcrossConcurrentCalls() throws Exception {
        long before = count("news_article");
        try (var threads = Executors.newFixedThreadPool(2)) {
            var first = threads.submit(() -> mvc.perform(post("/api/news/refresh"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.duplicates").value(84)).andReturn());
            var second = threads.submit(() -> mvc.perform(post("/api/news/refresh"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.inserted").value(0)).andReturn());
            first.get(20, TimeUnit.SECONDS);
            second.get(20, TimeUnit.SECONDS);
        }
        assertThat(count("news_article")).isEqualTo(before);
        assertThat(count("news_source")).isEqualTo(3);
    }

    @Test
    @Transactional
    void canonicalizesUrlsAndEnforcesRelationalConstraints() {
        var source = new NewsProvider.Source("TEST_URL", "Test source", null);
        var first = item(source, "https://EXAMPLE.com:443/test/../one#fragment", "NVDA");
        var duplicate = item(source, "https://example.com/one", "NVDA");
        assertThat(ingestion.store("test", NOW, List.of(first, duplicate)))
                .isEqualTo(new NewsCollector.Result(2, 1, 1));
        long article = jdbc.queryForObject(
                "SELECT id FROM news_article WHERE original_url = 'https://example.com/one'", Long.class);
        long nvda = idOf("NVDA");
        assertThatThrownBy(() -> jdbc.update("INSERT INTO news_stock VALUES (?, ?)", article, nvda))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO news_stock VALUES (?, ?)", article, Long.MAX_VALUE))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO industry (code, name) VALUES ('BROKEN', NULL)"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE industry SET parent_id = ? WHERE code = 'TECH'", Long.MAX_VALUE))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE news_article SET view_count = -1 WHERE id = ?", article))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rollsBackArticleSourceAndLinksAndRecordsFailedCollection() {
        long articles = count("news_article");
        long sources = count("news_source");
        long links = count("news_stock");
        var source = new NewsProvider.Source("ROLLBACK", "Rollback source", null);
        NewsProvider invalid = new NewsProvider() {
            @Override public String name() { return "rollback-fixture"; }
            @Override public List<Item> fetch(Instant now) {
                return List.of(item(source, "https://example.com/valid", "NVDA"),
                        item(source, "https://example.com/invalid", "UNKNOWN"));
            }
        };

        assertThatThrownBy(() -> new NewsCollector(invalid, ingestion, clock).refresh())
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(count("news_article")).isEqualTo(articles);
        assertThat(count("news_source")).isEqualTo(sources);
        assertThat(count("news_stock")).isEqualTo(links);
        assertThat(jdbc.queryForMap("""
                SELECT status, received_count, inserted_count FROM news_collection_log
                WHERE provider = 'rollback-fixture'
                """)).containsEntry("status", "FAILED").containsEntry("received_count", 2)
                .containsEntry("inserted_count", 0);
    }

    private NewsProvider.Item item(NewsProvider.Source source, String url, String stock) {
        return new NewsProvider.Item(source, url, "Fixture title", null, NOW, Set.of(stock), false, 0);
    }

    private long idOf(String symbol) {
        return jdbc.queryForObject("SELECT id FROM stock WHERE symbol = ?", Long.class, symbol);
    }

    private long count(String table) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
    }
}
