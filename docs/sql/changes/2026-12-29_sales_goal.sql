-- 이미 데이터가 있는 DB에 매출 목표(쇼핑몰·브랜드) 표를 더하는 변경분. 한 번만 실행
-- (새로 만드는 DB는 schema.sql·seed.sql에 들어 있어 필요 없음. 예시 목표도 함께)
SET NAMES utf8mb4;
CREATE TABLE brand_sales_goal (
  brand_id varchar(30) NOT NULL COMMENT '브랜드 아이디',
  goal_ym char(6) NOT NULL COMMENT '목표 월',
  goal_amount bigint NOT NULL COMMENT '목표 금액',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (brand_id, goal_ym),
  CONSTRAINT ck_brand_sales_goal_goal_ym CHECK (goal_ym REGEXP '^[0-9]{4}(0[1-9]|1[0-2])$'),
  CONSTRAINT ck_brand_sales_goal_goal_amount CHECK (goal_amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='브랜드 매출 목표';
ALTER TABLE brand_sales_goal ADD CONSTRAINT fk_brand_sales_goal_brand FOREIGN KEY (brand_id) REFERENCES brand (brand_id) ON DELETE CASCADE;

CREATE TABLE admin_sales_goal (
  goal_ym char(6) NOT NULL COMMENT '목표 월',
  goal_amount bigint NOT NULL COMMENT '목표 금액',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (goal_ym),
  CONSTRAINT ck_admin_sales_goal_goal_ym CHECK (goal_ym REGEXP '^[0-9]{4}(0[1-9]|1[0-2])$'),
  CONSTRAINT ck_admin_sales_goal_goal_amount CHECK (goal_amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='쇼핑몰 매출 목표';

INSERT INTO brand_sales_goal (brand_id, goal_ym, goal_amount, created_by, updated_by, created_at, updated_at) VALUES
  ('atelier-noon', '202612', 9000000, 'B:an_admin', 'B:an_admin', '2026-11-30 10:00:00', '2026-11-30 10:00:00'),
  ('atelier-noon', '202701', 9900000, 'B:an_admin', 'B:an_admin', '2026-12-01 09:00:00', '2026-12-01 09:00:00'),
  ('haru-bag', '202612', 5000000, 'B:hb_admin', 'B:hb_admin', '2026-11-30 10:00:00', '2026-11-30 10:00:00'),
  ('haru-bag', '202701', 5500000, 'B:hb_admin', 'B:hb_admin', '2026-12-01 09:00:00', '2026-12-01 09:00:00'),
  ('maison-pori', '202612', 3500000, 'B:mp_admin', 'B:mp_admin', '2026-11-30 10:00:00', '2026-11-30 10:00:00'),
  ('maison-pori', '202701', 3900000, 'B:mp_admin', 'B:mp_admin', '2026-12-01 09:00:00', '2026-12-01 09:00:00'),
  ('mono-shoes', '202612', 3000000, 'B:ms_admin', 'B:ms_admin', '2026-11-30 10:00:00', '2026-11-30 10:00:00'),
  ('mono-shoes', '202701', 3300000, 'B:ms_admin', 'B:ms_admin', '2026-12-01 09:00:00', '2026-12-01 09:00:00'),
  ('sora-studio', '202612', 3000000, 'B:an_admin', 'B:an_admin', '2026-11-30 10:00:00', '2026-11-30 10:00:00'),
  ('sora-studio', '202701', 3300000, 'B:an_admin', 'B:an_admin', '2026-12-01 09:00:00', '2026-12-01 09:00:00'),
  ('tread-lab', '202612', 7000000, 'B:ms_admin', 'B:ms_admin', '2026-11-30 10:00:00', '2026-11-30 10:00:00'),
  ('tread-lab', '202701', 7700000, 'B:ms_admin', 'B:ms_admin', '2026-12-01 09:00:00', '2026-12-01 09:00:00');

INSERT INTO admin_sales_goal (goal_ym, goal_amount, created_by, updated_by, created_at, updated_at) VALUES
  ('202611', 6000000, 'A:admin01', 'A:admin01', '2026-10-30 10:00:00', '2026-10-30 10:00:00'),
  ('202612', 50000000, 'A:admin01', 'A:admin01', '2026-11-30 10:00:00', '2026-11-30 10:00:00'),
  ('202701', 55000000, 'A:admin01', 'A:admin01', '2026-12-01 09:00:00', '2026-12-01 09:00:00');
