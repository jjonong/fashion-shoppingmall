-- 이미 데이터가 있는 DB에 자동 로그인 기기(운영자 세션·브랜드 관리자 세션) 표를 더하는 변경분. 한 번만 실행
-- (새로 만드는 DB는 schema.sql에 들어 있어 필요 없음. 예시 행은 넣지 않음)
SET NAMES utf8mb4;
CREATE TABLE admin_session (
  admin_id varchar(20) NOT NULL COMMENT '운영자 아이디',
  session_no int NOT NULL COMMENT '세션 번호',
  refresh_token_hash char(64) NOT NULL COMMENT '리프레시 토큰 검색값',
  device_name varchar(100) NULL COMMENT '기기 이름',
  ip_address varchar(45) NOT NULL COMMENT '접속 IP',
  last_used_at datetime NOT NULL COMMENT '마지막 사용일시',
  expires_at datetime NOT NULL COMMENT '만료일시',
  revoked_at datetime NULL COMMENT '폐기일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (admin_id, session_no),
  UNIQUE KEY uk_admin_session_token (refresh_token_hash),
  KEY ix_admin_session_expires (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='운영자 세션';
ALTER TABLE admin_session ADD CONSTRAINT fk_admin_session_admin_user FOREIGN KEY (admin_id) REFERENCES admin_user (admin_id) ON DELETE CASCADE;

CREATE TABLE brand_user_session (
  brand_user_id varchar(20) NOT NULL COMMENT '브랜드 관리자 아이디',
  session_no int NOT NULL COMMENT '세션 번호',
  refresh_token_hash char(64) NOT NULL COMMENT '리프레시 토큰 검색값',
  device_name varchar(100) NULL COMMENT '기기 이름',
  ip_address varchar(45) NOT NULL COMMENT '접속 IP',
  last_used_at datetime NOT NULL COMMENT '마지막 사용일시',
  expires_at datetime NOT NULL COMMENT '만료일시',
  revoked_at datetime NULL COMMENT '폐기일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (brand_user_id, session_no),
  UNIQUE KEY uk_brand_user_session_token (refresh_token_hash),
  KEY ix_brand_user_session_expires (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='브랜드 관리자 세션';
ALTER TABLE brand_user_session ADD CONSTRAINT fk_brand_user_session_brand_user FOREIGN KEY (brand_user_id) REFERENCES brand_user (brand_user_id) ON DELETE CASCADE;

