INSERT INTO app_user (username) VALUES ('demo');

INSERT INTO industry (code, name) VALUES
    ('TECH', 'Technology'),
    ('INDUSTRIAL', 'Industrials'),
    ('HEALTH', 'Health care');

INSERT INTO industry (code, name, parent_id)
SELECT 'CHIPS', 'Semiconductors', id FROM industry WHERE code = 'TECH'
UNION ALL
SELECT 'SOFTWARE', 'Software', id FROM industry WHERE code = 'TECH'
UNION ALL
SELECT 'TRANSPORT', 'Transportation', id FROM industry WHERE code = 'INDUSTRIAL'
UNION ALL
SELECT 'BIOTECH', 'Biotechnology', id FROM industry WHERE code = 'HEALTH';

INSERT INTO stock (symbol, name, industry_id)
SELECT 'NVDA', 'NVIDIA', id FROM industry WHERE code = 'CHIPS'
UNION ALL
SELECT 'AMD', 'Advanced Micro Devices', id FROM industry WHERE code = 'CHIPS'
UNION ALL
SELECT 'TSM', 'Taiwan Semiconductor', id FROM industry WHERE code = 'CHIPS'
UNION ALL
SELECT 'MSFT', 'Microsoft', id FROM industry WHERE code = 'SOFTWARE'
UNION ALL
SELECT 'ORCL', 'Oracle', id FROM industry WHERE code = 'SOFTWARE'
UNION ALL
SELECT 'CAT', 'Caterpillar', id FROM industry WHERE code = 'INDUSTRIAL'
UNION ALL
SELECT 'UPS', 'United Parcel Service', id FROM industry WHERE code = 'TRANSPORT'
UNION ALL
SELECT 'MRNA', 'Moderna', id FROM industry WHERE code = 'BIOTECH'
UNION ALL
SELECT 'BNTX', 'BioNTech', id FROM industry WHERE code = 'BIOTECH';

INSERT INTO watchlist (user_id, stock_id)
SELECT u.id, s.id FROM app_user u CROSS JOIN stock s
WHERE u.username = 'demo' AND s.symbol IN ('NVDA', 'MSFT', 'BNTX');
