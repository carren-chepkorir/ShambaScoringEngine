-- ============================================================
-- Reference data for development and testing.
--
-- IMPORTANT: these values are ILLUSTRATIVE approximations, not official
-- statistics. Replace them with sourced data (county agriculture offices,
-- KALRO, KNBS, NCPB / market price bulletins) before any real lending use.
-- ============================================================

-- ── County soil profiles ─────────────────────────────────────
INSERT INTO county_soil_profiles
    (county, typical_ph_min, typical_ph_max, nitrogen_level, phosphorus_level, acidity_risk, recommendation)
VALUES
    ('Trans-Nzoia', 5.00, 5.80, 'LOW',    'LOW',    'HIGH',     'Acidic soils common. Lime 1-2t/acre before planting; soil test advised.'),
    ('Uasin Gishu', 5.00, 5.60, 'LOW',    'LOW',    'HIGH',     'Acidic soils common. Lime and phosphate fertiliser improve maize yields.'),
    ('Kakamega',    4.80, 5.50, 'LOW',    'LOW',    'HIGH',     'Strongly acidic soils in places. Lime and organic matter recommended.'),
    ('Bungoma',     5.00, 5.70, 'LOW',    'LOW',    'HIGH',     'Acidic soils common. Soil testing and liming recommended.'),
    ('Kisumu',      5.80, 6.80, 'MEDIUM', 'MEDIUM', 'MODERATE', 'Mostly suitable pH. Standard DAP + CAN programme.'),
    ('Meru',        5.50, 6.50, 'MEDIUM', 'LOW',    'MODERATE', 'Some acidity on slopes. Light liming where pH is below 5.8.'),
    ('Nyeri',       5.20, 6.20, 'MEDIUM', 'LOW',    'MODERATE', 'Moderate acidity. Soil test before liming.'),
    ('Nakuru',      6.00, 7.20, 'MEDIUM', 'MEDIUM', 'LOW',      'Good pH for most crops. Standard fertiliser programme.'),
    ('Narok',       6.00, 7.20, 'MEDIUM', 'MEDIUM', 'LOW',      'Good pH. Watch for moisture stress in dry seasons.'),
    ('Machakos',    6.20, 7.50, 'LOW',    'LOW',    'LOW',      'Good pH but low fertility. Manure and water harvesting help.');

-- ── Market prices (KES per 90kg bag) ─────────────────────────
INSERT INTO market_prices (crop, market, price_kes) VALUES
    ('maize', 'National Average', 3400),
    ('maize', 'Kitale',   3100), ('maize', 'Eldoret',  3200), ('maize', 'Nakuru',   3500),
    ('maize', 'Kisumu',   3800), ('maize', 'Kakamega', 3700), ('maize', 'Bungoma',  3300),
    ('maize', 'Meru',     3600), ('maize', 'Nyeri',    3700), ('maize', 'Machakos', 4000),
    ('maize', 'Narok',    3300),

    ('beans', 'National Average', 8600),
    ('beans', 'Kitale',   8200), ('beans', 'Eldoret',  8300), ('beans', 'Nakuru',   8800),
    ('beans', 'Kisumu',   9200), ('beans', 'Kakamega', 9000), ('beans', 'Bungoma',  8500),
    ('beans', 'Meru',     8700), ('beans', 'Nyeri',    9000), ('beans', 'Machakos', 9400),
    ('beans', 'Narok',    8400),

    ('potatoes', 'National Average', 2200),
    ('potatoes', 'Nakuru', 2100), ('potatoes', 'Nyeri', 2200), ('potatoes', 'Meru', 2300),
    ('potatoes', 'Narok',  2000), ('potatoes', 'Eldoret', 2100),

    ('wheat', 'National Average', 4100),
    ('wheat', 'Narok', 4000), ('wheat', 'Eldoret', 4100), ('wheat', 'Nakuru', 4200);

-- ── Yield benchmarks (90kg bags per acre per season) ─────────
INSERT INTO county_yield_benchmarks (county, crop, avg_bags_per_acre, source) VALUES
    ('Trans-Nzoia', 'maize', 18.0, 'illustrative'),
    ('Uasin Gishu', 'maize', 16.0, 'illustrative'),
    ('Nakuru',      'maize', 12.0, 'illustrative'),
    ('Bungoma',     'maize', 12.0, 'illustrative'),
    ('Kakamega',    'maize', 10.0, 'illustrative'),
    ('Narok',       'maize', 11.0, 'illustrative'),
    ('Meru',        'maize',  9.0, 'illustrative'),
    ('Nyeri',       'maize',  9.0, 'illustrative'),
    ('Kisumu',      'maize',  8.0, 'illustrative'),
    ('Machakos',    'maize',  6.0, 'illustrative'),

    ('Bungoma',     'beans',  5.0, 'illustrative'),
    ('Kakamega',    'beans',  5.0, 'illustrative'),
    ('Meru',        'beans',  5.0, 'illustrative'),
    ('Nyeri',       'beans',  4.5, 'illustrative'),
    ('Machakos',    'beans',  3.5, 'illustrative'),

    ('Nyeri',       'potatoes', 60.0, 'illustrative'),
    ('Nakuru',      'potatoes', 65.0, 'illustrative'),
    ('Meru',        'potatoes', 55.0, 'illustrative'),
    ('Narok',       'potatoes', 60.0, 'illustrative'),

    ('Narok',       'wheat', 14.0, 'illustrative'),
    ('Uasin Gishu', 'wheat', 13.0, 'illustrative'),
    ('Nakuru',      'wheat', 12.0, 'illustrative');
