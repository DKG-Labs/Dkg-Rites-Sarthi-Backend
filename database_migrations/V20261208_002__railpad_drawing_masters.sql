-- V20261208_002 : Rail Pad drawing masters (docs/RailPad_Drawing_Masters_Plan.md)
-- Moves the hard-coded pad types, GRSP / CGRSP / NCRGRSP drawings and the NCRGRSP catalog into tables that
-- Admin / Super Admin can edit. Re-runnable: CREATE TABLE IF NOT EXISTS + INSERT IGNORE on unique keys.
-- Seed = today's frontend values (vendor RaiseRailPadProcessCallForm.jsx, RaiseRailPadInspectionCallForm.jsx,
-- IE FinalInspectionDashboard.jsx WEIGHT_TOLERANCE). NCRGRSP parts come in V20261208_003 (generated from
-- ncrgrspCatalog.js). Run on UAT first, then prod.

-- ---------------------------------------------------------------- tables
CREATE TABLE IF NOT EXISTS railpad_pad_type (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    name         VARCHAR(50)  NOT NULL,              -- e.g. "6.00mm NCRGRSP" (exact text stored on calls)
    family       VARCHAR(10)  NOT NULL,              -- GRSP / CGRSP / NCRGRSP
    thickness_mm DECIMAL(5,2) NOT NULL,
    sort_order   INT          NOT NULL DEFAULT 0,
    active       TINYINT(1)   NOT NULL DEFAULT 1,
    created_by   VARCHAR(50), created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_by   VARCHAR(50), updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_railpad_pad_type_name (name)
);

-- GRSP and CGRSP main drawings (one row per drawing per pad type)
CREATE TABLE IF NOT EXISTS railpad_grsp_drawing (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    pad_type_id  BIGINT       NOT NULL,
    drawing_no   VARCHAR(60)  NOT NULL,
    label        VARCHAR(150),
    max_weight_g DECIMAL(8,2),                       -- final inspection weight limit; NULL = none
    weight_test  TINYINT(1)   NOT NULL DEFAULT 1,     -- 0 = no weight test (T-4159)
    sort_order   INT          NOT NULL DEFAULT 0,
    active       TINYINT(1)   NOT NULL DEFAULT 1,
    created_by   VARCHAR(50), created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_by   VARCHAR(50), updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_railpad_grsp_drawing (pad_type_id, drawing_no),
    CONSTRAINT fk_railpad_grsp_drawing_type FOREIGN KEY (pad_type_id) REFERENCES railpad_pad_type (id)
);

CREATE TABLE IF NOT EXISTS railpad_cgrsp_drawing (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    pad_type_id  BIGINT       NOT NULL,
    drawing_no   VARCHAR(60)  NOT NULL,
    label        VARCHAR(150),
    max_weight_g DECIMAL(8,2),
    weight_test  TINYINT(1)   NOT NULL DEFAULT 1,
    sort_order   INT          NOT NULL DEFAULT 0,
    active       TINYINT(1)   NOT NULL DEFAULT 1,
    created_by   VARCHAR(50), created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_by   VARCHAR(50), updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_railpad_cgrsp_drawing (pad_type_id, drawing_no),
    CONSTRAINT fk_railpad_cgrsp_drawing_type FOREIGN KEY (pad_type_id) REFERENCES railpad_pad_type (id)
);

-- NCRGRSP main drawings (shared by 6 mm and 10 mm; flags say which thickness offers it)
CREATE TABLE IF NOT EXISTS railpad_ncrgrsp_drawing (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    code        VARCHAR(60)  NOT NULL,               -- e.g. "RT-6154", "RT-4865 (60E1)"
    label       VARCHAR(200),
    is_6mm      TINYINT(1)   NOT NULL DEFAULT 1,
    is_10mm     TINYINT(1)   NOT NULL DEFAULT 0,
    sort_order  INT          NOT NULL DEFAULT 0,
    active      TINYINT(1)   NOT NULL DEFAULT 1,
    created_by  VARCHAR(50), created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_by  VARCHAR(50), updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_railpad_ncrgrsp_drawing_code (code)
);

-- NCRGRSP catalog: sub drawings (parts) per main drawing with qty per set. A part can repeat in one drawing
-- in another section (RT-6154: RT-8886 x146 "Approach, Exit & Lead Portion" and x36 "Crossing Portion"),
-- so no unique key on (drawing, part); order kept by sort_order. drawing_id NULL = standalone sub drawing.
CREATE TABLE IF NOT EXISTS railpad_ncrgrsp_part (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    drawing_id      BIGINT,
    part_drawing_no VARCHAR(60)  NOT NULL,
    qty_per_set     INT          NOT NULL DEFAULT 1,
    description     VARCHAR(200),                    -- section / description as in the catalog
    sort_order      INT          NOT NULL DEFAULT 0,
    active          TINYINT(1)   NOT NULL DEFAULT 1,
    created_by      VARCHAR(50), created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_by      VARCHAR(50), updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY idx_railpad_ncrgrsp_part_drawing (drawing_id, sort_order),
    CONSTRAINT fk_railpad_ncrgrsp_part_drawing FOREIGN KEY (drawing_id) REFERENCES railpad_ncrgrsp_drawing (id)
);

-- Who changed what (add / edit / activate / deactivate) on any of the tables above
CREATE TABLE IF NOT EXISTS railpad_drawing_history (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    family      VARCHAR(20)  NOT NULL,               -- PAD_TYPE / GRSP / CGRSP / NCRGRSP / NCRGRSP_PART
    record_id   BIGINT       NOT NULL,
    action      VARCHAR(20)  NOT NULL,               -- ADD / EDIT / ACTIVATE / DEACTIVATE
    old_json    JSON,
    new_json    JSON,
    user_id     INT,
    emp_code    VARCHAR(30),
    user_name   VARCHAR(100),
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_railpad_drawing_history (family, record_id, created_at)
);

-- ---------------------------------------------------------------- seed: pad types
INSERT IGNORE INTO railpad_pad_type (name, family, thickness_mm, sort_order) VALUES
    ('6.00mm GRSP',     'GRSP',    6.00, 1),
    ('10.00mm GRSP',    'GRSP',   10.00, 2),
    ('6.20mm CGRSP',    'CGRSP',   6.20, 3),
    ('10.00mm CGRSP',   'CGRSP',  10.00, 4),
    ('6.00mm NCRGRSP',  'NCRGRSP', 6.00, 5),
    ('10.00mm NCRGRSP', 'NCRGRSP',10.00, 6);

-- ---------------------------------------------------------------- seed: GRSP (10.00mm GRSP has none today)
INSERT IGNORE INTO railpad_grsp_drawing (pad_type_id, drawing_no, label, max_weight_g, weight_test, sort_order)
SELECT t.id, v.drawing_no, v.drawing_no, v.max_weight_g, v.weight_test, v.sort_order
FROM railpad_pad_type t
JOIN (SELECT 'RDSO/T-3703' drawing_no, 161 max_weight_g, 1 weight_test, 1 sort_order
      UNION ALL SELECT 'RDSO/T-3711', 174, 1, 2
      UNION ALL SELECT 'RDSO/T-4159', NULL, 0, 3) v
WHERE t.name = '6.00mm GRSP';

-- ---------------------------------------------------------------- seed: CGRSP
INSERT IGNORE INTO railpad_cgrsp_drawing (pad_type_id, drawing_no, label, max_weight_g, weight_test, sort_order)
SELECT t.id, v.drawing_no, v.drawing_no, v.max_weight_g, 1, v.sort_order
FROM railpad_pad_type t
JOIN (SELECT 'RT-6618' drawing_no, 167 max_weight_g, 1 sort_order
      UNION ALL SELECT 'RT-8327', 154, 2) v
WHERE t.name = '6.20mm CGRSP';

INSERT IGNORE INTO railpad_cgrsp_drawing (pad_type_id, drawing_no, label, max_weight_g, weight_test, sort_order)
SELECT t.id, v.drawing_no, v.drawing_no, v.max_weight_g, 1, v.sort_order
FROM railpad_pad_type t
JOIN (SELECT 'RT-8528' drawing_no, 445 max_weight_g, 1 sort_order
      UNION ALL SELECT 'RT-8694', 445, 2
      UNION ALL SELECT 'RT-8747', 425, 3
      UNION ALL SELECT 'RT-8998', 445, 4) v
WHERE t.name = '10.00mm CGRSP';

-- ---------------------------------------------------------------- seed: NCRGRSP main drawings (process call list, same order)
INSERT IGNORE INTO railpad_ncrgrsp_drawing (code, label, is_6mm, is_10mm, sort_order) VALUES
    ('RT-4966',            'RT-4966 (6 mm NCR GRSP Turnout)', 1, 0, 1),
    ('RT-6154',            'RT-6154 (1 in 12 TWB Switch for 60 Kg)', 1, 1, 2),
    ('RT-6155',            'RT-6155 (1 in 12 60kg TWS Drg. No. T-6155)', 1, 1, 3),
    ('RT-8779',            'RT-8779 (60 kg 1 in 12 Turnout per Set Alt-3)', 1, 0, 4),
    ('RT-9774',            'RT-9774 (TWS 60 Kg 1 in 8.5 Alt-2)', 1, 0, 5),
    ('RT-4218',            'RT-4218 (60 kg 1 in 12 Turnout Alt.6)', 1, 0, 6),
    ('RT-4218_1',          'RT-4218_1 (Annexure-E 60 kg 1 in 12 Turnout)', 1, 1, 7),
    ('RT-4865 (52 KG)',    'RT-4865 (52 KG) (1 in 8.5 / 52 KG Turnout)', 1, 1, 8),
    ('RT-4865 (60E1)',     'RT-4865 (60E1) (1 in 8.5 Turnout with 60E1 rail)', 1, 1, 9),
    ('RT-4967 (60E1)',     'RT-4967 (60E1) (1 in 8.5 CMS Crossing, 60E1)', 1, 1, 10),
    ('RT-4865 Alt-8',      'RT-4865 Alt-8 (6 mm 1 in 8.5 Turnout with 60E1 rail Alt-8)', 1, 0, 11),
    ('RT-4865 Alt-9',      'RT-4865 Alt-9 (6 mm Thick Pocket Type 1 in 8.5 Alt-09)', 1, 0, 12),
    ('RT-4220',            'RT-4220 (6 mm Turnout)', 1, 0, 13),
    ('RT-4967',            'RT-4967 (6 mm Turnout)', 1, 0, 14),
    ('RT-6068',            'RT-6068 (6 mm Derailing Switch 1 in 8.5)', 1, 1, 15),
    ('RT-8893 to RT-8905', 'RT-8893 to RT-8905 (Turnout Series)', 1, 0, 16),
    ('RT-8886 to RT-8889', 'RT-8886 to RT-8889 (Turnout Series)', 1, 0, 17),
    ('RT-4734',            'RT-4734 (1 in 12 CMS x-ing B.G. for 52 Kg)', 1, 1, 18),
    ('RT-4733',            'RT-4733 (1 in 12 O.R. T/out for 52 Kg)', 1, 1, 19),
    ('RT-4867',            'RT-4867 (1 in 8.5 T/out for 52 Kg)', 1, 1, 20),
    ('RT-5691',            'RT-5691 (6 mm Thick 1 in 16 Turnout ORS)', 1, 1, 21),
    ('RT-5691-1',          'RT-5691-1 (1 in 16 Turnout with 11200 mm O.R. Switch)', 1, 1, 22),
    ('RT-5691-2',          'RT-5691-2 (1 in 16 Turnout with 11200 mm O.R. Switch & C.M.S. X-ing Alt-2)', 1, 1, 23),
    ('RT-5693',            'RT-5693 (6 mm Thick CMS Crossing 1 in 16)', 1, 1, 24),
    ('RT-5693-1',          'RT-5693-1 (1 in 16 C.M.S. Crossing)', 1, 1, 25),
    ('RT-10241',           'RT-10241 (6 mm Thick TWS 1 in 16 Turnout, 60 kg)', 1, 1, 26),
    ('RT-10242',           'RT-10242 (11200 mm Curved Switch 1 in 16, 60 kg)', 1, 1, 27),
    ('RT-10243',           'RT-10243 (6 mm Thick CMS Crossing 1 in 16, 60 kg)', 1, 1, 28),
    ('RT-8822',            'RT-8822 (10 mm Thick for TWSEJ)', 1, 1, 29),
    ('RT-9790',            'RT-9790 (Pocket Type 1 in 12 Turnout for 25T Axle Load)', 1, 1, 30),
    ('RT-4732',            'RT-4732 (6 mm Turnout)', 1, 0, 31),
    ('RT-9841',            'RT-9841 (10 mm 1 in 8.5 60E1 Turnout)', 1, 0, 32),
    ('RT-5836',            'RT-5836 (6 mm Thick NCR GRSP Turnout)', 1, 0, 33),
    ('RT-10070',           'RT-10070 (10 mm Thick 1 in 16 Turnout)', 0, 1, 34),
    ('RT-9842 to RT-9843', 'RT-9842 to RT-9843 (10 mm Turnout Series)', 0, 1, 35),  -- form had "T-9842 to T-9843"; catalog key spelling kept
    ('RT-7014 to RT-7021', 'RT-7014 to RT-7021 (6 mm Crossing Portion 1 in 12 Turnout)', 1, 1, 36);

-- ---------------------------------------------------------------- check
SELECT 'pad types' t, COUNT(*) n FROM railpad_pad_type
UNION ALL SELECT 'grsp', COUNT(*) FROM railpad_grsp_drawing
UNION ALL SELECT 'cgrsp', COUNT(*) FROM railpad_cgrsp_drawing
UNION ALL SELECT 'ncrgrsp', COUNT(*) FROM railpad_ncrgrsp_drawing;
-- expect: 6, 3, 6, 36
