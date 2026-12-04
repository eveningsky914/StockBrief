package com.stockbrief;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Repository
class StatisticsQueries {
    private final NamedParameterJdbcTemplate jdbc;

    StatisticsQueries(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    record Day(@JsonProperty("report_date") LocalDate date, long articles) {}

    record Report(List<Map<String, Object>> byStock, List<Map<String, Object>> byIndustry,
                  List<Day> byDay, List<Map<String, Object>> topNewsByStock,
                  List<Map<String, Object>> latestWatched, List<Map<String, Object>> quietWatched,
                  List<Map<String, Object>> bySource, List<Map<String, Object>> periods) {}

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    Report report(DateRange dates, int minSourceArticles) {
        long days = ChronoUnit.DAYS.between(dates.from(), dates.to()) + 1;
        if (days > 366) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Statistics support up to 366 days");
        }
        LocalDate previousStart = dates.from().minusDays(days);
        var args = dates.parameters()
                .addValue("previousStart", previousStart.atStartOfDay())
                .addValue("username", UserRepository.DEMO)
                .addValue("minimum", minSourceArticles);

        var byStock = jdbc.queryForList("""
                SELECT s.id AS stock_id, s.symbol, s.name, COUNT(n.id) AS articles
                FROM stock s
                LEFT JOIN news_stock ns ON ns.stock_id = s.id
                LEFT JOIN news_article n ON n.id = ns.article_id
                    AND n.published_at >= :start AND n.published_at < :end
                GROUP BY s.id, s.symbol, s.name
                ORDER BY articles DESC, s.symbol
                """, args);
        var byIndustry = jdbc.queryForList("""
                SELECT COALESCE(parent.name, i.name) AS industry,
                       COALESCE(parent.id, i.id) AS industry_id, COUNT(DISTINCT n.id) AS articles
                FROM industry i
                LEFT JOIN industry parent ON parent.id = i.parent_id
                LEFT JOIN stock s ON s.industry_id = i.id
                LEFT JOIN news_stock ns ON ns.stock_id = s.id
                LEFT JOIN news_article n ON n.id = ns.article_id
                    AND n.published_at >= :start AND n.published_at < :end
                GROUP BY COALESCE(parent.id, i.id), COALESCE(parent.name, i.name)
                ORDER BY articles DESC, industry
                """, args);
        var dailyCounts = jdbc.query("""
                SELECT CAST(n.published_at AS DATE) AS report_date, COUNT(*) AS articles
                FROM news_article n
                WHERE n.published_at >= :start AND n.published_at < :end
                GROUP BY CAST(n.published_at AS DATE)
                ORDER BY report_date
                """, args, (rs, row) -> new Day(rs.getObject("report_date", LocalDate.class), rs.getLong("articles")))
                .stream().collect(Collectors.toMap(Day::date, Day::articles));
        var byDay = dates.from().datesUntil(dates.to().plusDays(1))
                .map(date -> new Day(date, dailyCounts.getOrDefault(date, 0L)))
                .toList();
        var topNewsByStock = jdbc.queryForList("""
                WITH ranked AS (
                    SELECT s.symbol, n.id AS article_id, n.title, n.view_count AS views,
                           RANK() OVER (PARTITION BY s.id ORDER BY n.view_count DESC) AS popularity_rank,
                           n.published_at
                    FROM news_stock ns
                    INNER JOIN stock s ON s.id = ns.stock_id
                    INNER JOIN news_article n ON n.id = ns.article_id
                    WHERE n.published_at >= :start AND n.published_at < :end
                )
                SELECT symbol, article_id, title, views, popularity_rank
                FROM ranked
                WHERE popularity_rank <= 3
                ORDER BY symbol, popularity_rank, published_at DESC, article_id DESC
                """, args);
        var latestWatched = jdbc.queryForList("""
                WITH ranked AS (
                    SELECT s.symbol, n.id AS article_id, n.title,
                           ROW_NUMBER() OVER (
                               PARTITION BY s.id ORDER BY n.published_at DESC, n.id DESC
                           ) AS position_in_stock
                    FROM watchlist w
                    INNER JOIN app_user u ON u.id = w.user_id
                    INNER JOIN stock s ON s.id = w.stock_id
                    INNER JOIN news_stock ns ON ns.stock_id = s.id
                    INNER JOIN news_article n ON n.id = ns.article_id
                    WHERE u.username = :username AND n.published_at >= :start AND n.published_at < :end
                )
                SELECT symbol, article_id, title FROM ranked
                WHERE position_in_stock = 1 ORDER BY symbol
                """, args);
        var quietWatched = jdbc.queryForList("""
                SELECT s.id AS stock_id, s.symbol, s.name
                FROM watchlist w
                INNER JOIN app_user u ON u.id = w.user_id
                INNER JOIN stock s ON s.id = w.stock_id
                WHERE u.username = :username
                  AND NOT EXISTS (
                      SELECT 1
                      FROM news_stock ns INNER JOIN news_article n ON n.id = ns.article_id
                      WHERE ns.stock_id = s.id AND n.published_at >= :start AND n.published_at < :end
                  )
                ORDER BY s.symbol
                """, args);
        var bySource = jdbc.queryForList("""
                SELECT src.id AS source_id, src.name AS source, COUNT(n.id) AS articles,
                       COALESCE(SUM(n.view_count), 0) AS total_views, AVG(n.view_count) AS avg_views
                FROM news_source src
                LEFT JOIN news_article n ON n.source_id = src.id
                    AND n.published_at >= :start AND n.published_at < :end
                GROUP BY src.id, src.name
                HAVING COUNT(n.id) >= :minimum
                ORDER BY articles DESC, src.id
                """, args);
        var periods = jdbc.queryForList("""
                SELECT 'current' AS period_key, COUNT(*) AS articles
                FROM news_article WHERE published_at >= :start AND published_at < :end
                UNION ALL
                SELECT 'previous' AS period_key, COUNT(*) AS articles
                FROM news_article WHERE published_at >= :previousStart AND published_at < :start
                """, args);
        return new Report(byStock, byIndustry, byDay, topNewsByStock, latestWatched, quietWatched, bySource, periods);
    }
}
