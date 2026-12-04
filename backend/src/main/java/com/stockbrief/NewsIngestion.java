package com.stockbrief;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class NewsIngestion {
    private final JdbcTemplate jdbc;
    private final UserRepository users;
    private final Clock clock;

    NewsIngestion(JdbcTemplate jdbc, UserRepository users, Clock clock) {
        this.jdbc = jdbc;
        this.users = users;
        this.clock = clock;
    }

    @Transactional
    NewsCollector.Result store(String provider, Instant started, List<NewsProvider.Item> items) {
        Objects.requireNonNull(users.lockByUsername(UserRepository.DEMO), "Demo user is missing");
        int inserted = 0;
        for (NewsProvider.Item item : items) {
            String url = canonicalUrl(item.url());
            String hash = hash(url);
            if (findId("SELECT id FROM news_article WHERE url_hash = ?", hash) != null) {
                continue;
            }

            long sourceId = lookupOrCreateSource(item.source());
            long articleId = insertArticle(item, sourceId, url, hash);
            for (String symbol : item.symbols().stream().sorted().toList()) {
                Long stockId = findId("SELECT id FROM stock WHERE symbol = ?", symbol);
                if (stockId == null) {
                    throw new IllegalArgumentException("Unknown stock symbol: " + symbol);
                }
                jdbc.update("INSERT INTO news_stock (article_id, stock_id) VALUES (?, ?)", articleId, stockId);
            }
            inserted++;
        }

        int duplicates = items.size() - inserted;
        writeLog(provider, started, "SUCCESS", items.size(), inserted, duplicates, null);
        return new NewsCollector.Result(items.size(), inserted, duplicates);
    }

    void logFailure(String provider, Instant started, int received, String error) {
        writeLog(provider, started, "FAILED", received, 0, 0, error);
    }

    private void writeLog(String provider, Instant started, String status, int received,
                          int inserted, int duplicates, String error) {
        jdbc.update("""
                INSERT INTO news_collection_log
                    (provider, started_at, finished_at, status, received_count, inserted_count, duplicate_count,
                     error_message)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, provider, utc(started), utc(clock.instant()), status, received, inserted, duplicates, error);
    }

    private long lookupOrCreateSource(NewsProvider.Source source) {
        Long id = findId("SELECT id FROM news_source WHERE code = ?", source.code());
        if (id != null) {
            return id;
        }

        jdbc.update("INSERT INTO news_source (code, name, homepage_url) VALUES (?, ?, ?)",
                source.code(), source.name(), source.homepageUrl());
        return Objects.requireNonNull(findId("SELECT id FROM news_source WHERE code = ?", source.code()));
    }

    private Long findId(String sql, String key) {
        try {
            return jdbc.queryForObject(sql, Long.class, key);
        } catch (EmptyResultDataAccessException missing) {
            return null;
        }
    }

    private long insertArticle(NewsProvider.Item item, long sourceId, String url, String hash) {
        var key = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO news_article
                        (url_hash, original_url, title, summary, published_at, source_id, is_mock, view_count)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, hash);
            statement.setString(2, url);
            statement.setString(3, item.title());
            statement.setString(4, item.summary());
            statement.setObject(5, utc(item.publishedAt()));
            statement.setLong(6, sourceId);
            statement.setBoolean(7, item.mock());
            statement.setInt(8, item.initialViews());
            return statement;
        }, key);
        return Objects.requireNonNull(key.getKey()).longValue();
    }

    private static String canonicalUrl(String input) {
        URI uri = URI.create(input.strip()).normalize();
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if ((!scheme.equals("https") && !scheme.equals("http"))
                || uri.getHost() == null || uri.getRawUserInfo() != null) {
            throw new IllegalArgumentException("Expected an HTTP(S) article URL");
        }
        int port = uri.getPort();
        boolean defaultPort = port == -1 || scheme.equals("https") && port == 443
                || scheme.equals("http") && port == 80;
        String path = uri.getRawPath();
        String query = uri.getRawQuery();
        return scheme + "://" + uri.getHost().toLowerCase(Locale.ROOT)
                + (defaultPort ? "" : ":" + port)
                + (path.isEmpty() ? "/" : path)
                + (query == null ? "" : "?" + query);
    }

    private static String hash(String url) {
        try {
            var sha256 = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha256.digest(url.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
