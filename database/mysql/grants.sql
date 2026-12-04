-- Run as a MySQL administrator after schema and seed installation.
CREATE USER 'stockbrief_app'@'127.0.0.1' IDENTIFIED BY RANDOM PASSWORD;

GRANT SELECT ON stockbrief.* TO 'stockbrief_app'@'127.0.0.1';
-- InnoDB requires a write privilege in addition to SELECT for FOR UPDATE.
GRANT UPDATE (username) ON stockbrief.app_user TO 'stockbrief_app'@'127.0.0.1';
GRANT INSERT, DELETE ON stockbrief.watchlist TO 'stockbrief_app'@'127.0.0.1';
GRANT INSERT, DELETE ON stockbrief.bookmark TO 'stockbrief_app'@'127.0.0.1';
GRANT INSERT ON stockbrief.news_source TO 'stockbrief_app'@'127.0.0.1';
GRANT INSERT ON stockbrief.news_article TO 'stockbrief_app'@'127.0.0.1';
GRANT UPDATE (view_count) ON stockbrief.news_article TO 'stockbrief_app'@'127.0.0.1';
GRANT INSERT ON stockbrief.news_stock TO 'stockbrief_app'@'127.0.0.1';
GRANT INSERT ON stockbrief.news_collection_log TO 'stockbrief_app'@'127.0.0.1';
