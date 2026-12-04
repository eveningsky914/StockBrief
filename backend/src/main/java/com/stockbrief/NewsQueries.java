package com.stockbrief;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
class NewsQueries {
    private final NamedParameterJdbcTemplate named;
    private final JdbcTemplate jdbc;

    NewsQueries(NamedParameterJdbcTemplate named, JdbcTemplate jdbc) {
        this.named = named;
        this.jdbc = jdbc;
    }

    enum Sort { LATEST, POPULAR }

    record Filter(String query, String ticker, Long stockId, Long sourceId, boolean watched,
                  boolean bookmarked, DateRange dates, Sort sort, int page) {}

    record Article(long id, String title, String summary, String originalUrl, LocalDateTime publishedAt,
                   String source, boolean mock, long views, boolean bookmarked, List<String> symbols) {}

    record Page(List<Article> items, boolean hasMore) {}

    record Source(long id, String code, String name, String homepageUrl) {}

    Page search(Filter filter) {
        final int pageSize = 20;
        var parameters = filter.dates().parameters()
                .addValue("user", UserRepository.DEMO)
                .addValue("limit", pageSize + 1)
                .addValue("offset", filter.page() * (long) pageSize);
        var sql = new StringBuilder("""
                SELECT n.id, n.title, n.summary, n.original_url, n.published_at, n.is_mock, n.view_count,
                       src.name AS source_name, b.id IS NOT NULL AS bookmarked,
                       (
                           SELECT GROUP_CONCAT(s.symbol ORDER BY s.symbol SEPARATOR ',')
                           FROM news_stock ns JOIN stock s ON s.id = ns.stock_id
                           WHERE ns.article_id = n.id
                       ) AS symbols
                FROM news_article n
                INNER JOIN news_source src ON src.id = n.source_id
                INNER JOIN app_user u ON u.username = :user
                LEFT JOIN bookmark b ON b.article_id = n.id AND b.user_id = u.id
                WHERE 1 = 1
                """);

        if (!filter.query().isBlank()) {
            parameters.addValue("keyword", PortfolioService.containsPattern(filter.query()));
            sql.append("""
                    AND (LOWER(n.title) LIKE :keyword ESCAPE '!'
                         OR LOWER(n.summary) LIKE :keyword ESCAPE '!')
                    """);
        }
        if (!filter.ticker().isBlank()) {
            String ticker = filter.ticker().strip().toUpperCase(Locale.ROOT);
            if (!ticker.matches("[A-Z0-9]{1,16}")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ticker must consist of letters or digits");
            }
            parameters.addValue("ticker", "(^|[^A-Z0-9_])" + ticker + "([^A-Z0-9_]|$)");
            sql.append("""
                    AND REGEXP_LIKE(UPPER(CONCAT(n.title, ' ', COALESCE(n.summary, ''))), :ticker)
                    """);
        }
        if (filter.stockId() != null) {
            parameters.addValue("stockId", filter.stockId());
            sql.append("""
                    AND EXISTS (SELECT 1 FROM news_stock ns WHERE ns.article_id = n.id AND ns.stock_id = :stockId)
                    """);
        }
        if (filter.sourceId() != null) {
            parameters.addValue("sourceId", filter.sourceId());
            sql.append("AND src.id = :sourceId\n");
        }
        if (filter.watched()) {
            sql.append("""
                    AND EXISTS (
                        SELECT 1 FROM news_stock ns
                        JOIN watchlist w ON w.stock_id = ns.stock_id
                        WHERE ns.article_id = n.id AND w.user_id = u.id
                    )
                    """);
        }
        if (filter.bookmarked()) {
            sql.append("AND b.id IS NOT NULL\n");
        }
        if (filter.dates().from() != null) {
            sql.append("AND n.published_at >= :start\n");
        }
        if (filter.dates().to() != null) {
            sql.append("AND n.published_at < :end\n");
        }
        sql.append(filter.sort() == Sort.POPULAR
                ? "ORDER BY n.view_count DESC, n.published_at DESC, n.id DESC\n"
                : "ORDER BY n.published_at DESC, n.id DESC\n");
        sql.append("LIMIT :limit OFFSET :offset");

        List<Article> articles = named.query(sql.toString(), parameters, (rs, row) -> {
            String symbols = rs.getString("symbols");
            return new Article(rs.getLong("id"), rs.getString("title"), rs.getString("summary"),
                    rs.getString("original_url"), rs.getObject("published_at", LocalDateTime.class),
                    rs.getString("source_name"), rs.getBoolean("is_mock"), rs.getLong("view_count"),
                    rs.getBoolean("bookmarked"), symbols == null ? List.of() : List.of(symbols.split(",")));
        });
        return new Page(articles.stream().limit(pageSize).toList(), articles.size() > pageSize);
    }

    List<Source> sources() {
        return jdbc.query("SELECT id, code, name, homepage_url FROM news_source ORDER BY name, id",
                (rs, row) -> new Source(rs.getLong("id"), rs.getString("code"), rs.getString("name"),
                        rs.getString("homepage_url")));
    }

    void recordView(long id) {
        if (jdbc.update("UPDATE news_article SET view_count = view_count + 1 WHERE id = ?", id) == 0) {
            throw PortfolioService.missing("News article");
        }
    }
}
