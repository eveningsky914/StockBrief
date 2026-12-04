CREATE TABLE app_user (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(80) NOT NULL UNIQUE
);

CREATE TABLE industry (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(32) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    parent_id BIGINT,
    CONSTRAINT fk_industry_parent FOREIGN KEY (parent_id) REFERENCES industry(id)
);

CREATE TABLE stock (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    symbol VARCHAR(16) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    industry_id BIGINT NOT NULL,
    CONSTRAINT fk_stock_industry FOREIGN KEY (industry_id) REFERENCES industry(id)
);

CREATE TABLE watchlist (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    stock_id BIGINT NOT NULL,
    CONSTRAINT uq_watchlist_user_stock UNIQUE (user_id, stock_id),
    CONSTRAINT fk_watchlist_user FOREIGN KEY (user_id) REFERENCES app_user(id),
    CONSTRAINT fk_watchlist_stock FOREIGN KEY (stock_id) REFERENCES stock(id)
);

CREATE TABLE news_source (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(32) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    homepage_url VARCHAR(1024)
);

CREATE TABLE news_article (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    url_hash CHAR(64) NOT NULL UNIQUE,
    original_url VARCHAR(1024) NOT NULL,
    title VARCHAR(250) NOT NULL,
    summary VARCHAR(1000),
    published_at DATETIME(6) NOT NULL,
    source_id BIGINT NOT NULL,
    is_mock BOOLEAN NOT NULL,
    view_count BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_article_source FOREIGN KEY (source_id) REFERENCES news_source(id),
    CONSTRAINT ck_article_views CHECK (view_count >= 0)
);

CREATE TABLE news_stock (
    article_id BIGINT NOT NULL,
    stock_id BIGINT NOT NULL,
    PRIMARY KEY (article_id, stock_id),
    CONSTRAINT fk_news_stock_article FOREIGN KEY (article_id) REFERENCES news_article(id),
    CONSTRAINT fk_news_stock_stock FOREIGN KEY (stock_id) REFERENCES stock(id)
);

CREATE TABLE bookmark (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    article_id BIGINT NOT NULL,
    CONSTRAINT fk_bookmark_user FOREIGN KEY (user_id) REFERENCES app_user(id),
    CONSTRAINT fk_bookmark_article FOREIGN KEY (article_id) REFERENCES news_article(id)
);

ALTER TABLE bookmark ADD CONSTRAINT uq_bookmark_user_article UNIQUE (user_id, article_id);

CREATE TABLE news_collection_log (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    provider VARCHAR(40) NOT NULL,
    started_at DATETIME(6) NOT NULL,
    finished_at DATETIME(6) NOT NULL,
    status VARCHAR(16) NOT NULL,
    received_count INT NOT NULL,
    inserted_count INT NOT NULL,
    duplicate_count INT NOT NULL,
    error_message VARCHAR(250),
    CONSTRAINT ck_collection_status CHECK (status IN ('SUCCESS', 'FAILED'))
);

CREATE INDEX ix_article_published ON news_article (published_at, id);
CREATE INDEX ix_article_source_published ON news_article (source_id, published_at);
CREATE INDEX ix_news_stock_stock_article ON news_stock (stock_id, article_id);
