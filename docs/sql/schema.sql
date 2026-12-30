-- 패션 브랜드 입점형 쇼핑몰 DDL
-- 자동 생성: tools/design-doc/sql.js (원본 docs/erd.dbml). 직접 고치지 말고 npm run sql
-- MySQL 8.0.16 이상 (CHECK 제약), utf8mb4 / utf8mb4_0900_ai_ci
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS admin_sales_goal;
DROP TABLE IF EXISTS visit_product_daily;
DROP TABLE IF EXISTS visit_page_daily;
DROP TABLE IF EXISTS visit_daily;
DROP TABLE IF EXISTS admin_role_permission;
DROP TABLE IF EXISTS admin_role;
DROP TABLE IF EXISTS admin_access_log;
DROP TABLE IF EXISTS admin_role_history;
DROP TABLE IF EXISTS admin_session;
DROP TABLE IF EXISTS admin_login;
DROP TABLE IF EXISTS admin_user;
DROP TABLE IF EXISTS common_code;
DROP TABLE IF EXISTS common_code_group;
DROP TABLE IF EXISTS product_question_answer;
DROP TABLE IF EXISTS product_question;
DROP TABLE IF EXISTS product_review_helpful;
DROP TABLE IF EXISTS product_review_reply;
DROP TABLE IF EXISTS product_review_image;
DROP TABLE IF EXISTS product_review;
DROP TABLE IF EXISTS member_point_history;
DROP TABLE IF EXISTS member_point;
DROP TABLE IF EXISTS order_item_coupon;
DROP TABLE IF EXISTS order_coupon;
DROP TABLE IF EXISTS member_coupon;
DROP TABLE IF EXISTS coupon_target;
DROP TABLE IF EXISTS coupon;
DROP TABLE IF EXISTS delivery_claim_history;
DROP TABLE IF EXISTS delivery_claim_item;
DROP TABLE IF EXISTS delivery_claim_pickup;
DROP TABLE IF EXISTS delivery_claim;
DROP TABLE IF EXISTS delivery_carrier;
DROP TABLE IF EXISTS delivery_tracking;
DROP TABLE IF EXISTS delivery_shipment_item;
DROP TABLE IF EXISTS delivery_shipment;
DROP TABLE IF EXISTS payment_cash_receipt;
DROP TABLE IF EXISTS payment_cancel_item;
DROP TABLE IF EXISTS payment_vaccount;
DROP TABLE IF EXISTS payment_card;
DROP TABLE IF EXISTS payment;
DROP TABLE IF EXISTS order_cancel_request_history;
DROP TABLE IF EXISTS order_cancel_request_item;
DROP TABLE IF EXISTS order_cancel_request;
DROP TABLE IF EXISTS order_terms_agreement;
DROP TABLE IF EXISTS order_no_counter;
DROP TABLE IF EXISTS order_item_history;
DROP TABLE IF EXISTS order_delivery_history;
DROP TABLE IF EXISTS order_delivery;
DROP TABLE IF EXISTS order_item;
DROP TABLE IF EXISTS order_brand;
DROP TABLE IF EXISTS orders;
DROP TABLE IF EXISTS cart_item;
DROP TABLE IF EXISTS search_related_keyword;
DROP TABLE IF EXISTS search_log;
DROP TABLE IF EXISTS product_restock_alert;
DROP TABLE IF EXISTS product_like;
DROP TABLE IF EXISTS product_stock_history;
DROP TABLE IF EXISTS product_option_stock;
DROP TABLE IF EXISTS product_notice;
DROP TABLE IF EXISTS product_category_measure_item;
DROP TABLE IF EXISTS product_measure_item;
DROP TABLE IF EXISTS product_size_measure;
DROP TABLE IF EXISTS product_std_care;
DROP TABLE IF EXISTS product_std_material;
DROP TABLE IF EXISTS product_std_color;
DROP TABLE IF EXISTS product_category;
DROP TABLE IF EXISTS product_care;
DROP TABLE IF EXISTS product_material;
DROP TABLE IF EXISTS product_label_image;
DROP TABLE IF EXISTS product_image;
DROP TABLE IF EXISTS product_option;
DROP TABLE IF EXISTS product_size;
DROP TABLE IF EXISTS product_color;
DROP TABLE IF EXISTS product_inspect_history;
DROP TABLE IF EXISTS product_stat;
DROP TABLE IF EXISTS product_detail;
DROP TABLE IF EXISTS product;
DROP TABLE IF EXISTS brand_sales_goal;
DROP TABLE IF EXISTS seller_settle_account;
DROP TABLE IF EXISTS seller_commission;
DROP TABLE IF EXISTS settlement_item;
DROP TABLE IF EXISTS settlement;
DROP TABLE IF EXISTS shipping_extra_zipcode;
DROP TABLE IF EXISTS brand_shipping_policy;
DROP TABLE IF EXISTS brand_user_access_log;
DROP TABLE IF EXISTS brand_user_brand;
DROP TABLE IF EXISTS brand_user_session;
DROP TABLE IF EXISTS brand_user_login;
DROP TABLE IF EXISTS brand_user;
DROP TABLE IF EXISTS brand_like;
DROP TABLE IF EXISTS brand_status_history;
DROP TABLE IF EXISTS brand;
DROP TABLE IF EXISTS seller_status_history;
DROP TABLE IF EXISTS seller;
DROP TABLE IF EXISTS member_notification_setting;
DROP TABLE IF EXISTS member_terms_agreement;
DROP TABLE IF EXISTS terms;
DROP TABLE IF EXISTS member_password_history;
DROP TABLE IF EXISTS member_token;
DROP TABLE IF EXISTS member_session;
DROP TABLE IF EXISTS member_login_history;
DROP TABLE IF EXISTS member_status_history;
DROP TABLE IF EXISTS member_grade_history;
DROP TABLE IF EXISTS member_grade_benefit;
DROP TABLE IF EXISTS member_grade;
DROP TABLE IF EXISTS style;
DROP TABLE IF EXISTS member_style;
DROP TABLE IF EXISTS member_address;
DROP TABLE IF EXISTS member_social_account;
DROP TABLE IF EXISTS member_withdrawal;
DROP TABLE IF EXISTS member_refund_account;
DROP TABLE IF EXISTS member_body;
DROP TABLE IF EXISTS member_login;
DROP TABLE IF EXISTS member_account;
SET FOREIGN_KEY_CHECKS = 1;

-- 회원
CREATE TABLE member_account (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  password_hash varchar(255) NULL COMMENT '비밀번호(해시)',
  member_name varchar(50) NOT NULL COMMENT '회원 이름',
  nickname varchar(30) NOT NULL COMMENT '회원 닉네임',
  email varchar(100) NOT NULL COMMENT '이메일',
  phone_enc varchar(255) NULL COMMENT '회원 휴대폰 번호(암호화)',
  phone_hash char(64) NULL COMMENT '회원 휴대폰 번호 검색값',
  birth_date date NOT NULL COMMENT '회원 생년월일',
  gender char(1) NOT NULL COMMENT '회원 성별',
  profile_image_url varchar(500) NULL COMMENT '회원 프로필 사진 경로',
  profile_intro varchar(200) NULL COMMENT '회원 소개글',
  ci_hash char(64) NULL COMMENT '회원 중복 가입 확인값(CI)',
  join_channel varchar(20) NOT NULL COMMENT '회원 가입 경로',
  verified_at datetime NOT NULL COMMENT '회원 본인인증일시',
  email_verified_at datetime NULL COMMENT '이메일 인증일시',
  grade_code varchar(20) NOT NULL DEFAULT 'GREEN' COMMENT '회원 등급 코드',
  status varchar(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '상태',
  suspended_until datetime NULL COMMENT '정지 종료일시',
  nickname_changed_at datetime NULL COMMENT '회원 닉네임 변경일시',
  withdrawn_at datetime NULL COMMENT '회원 탈퇴일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id),
  UNIQUE KEY uk_member_email (email),
  UNIQUE KEY uk_member_nickname (nickname),
  UNIQUE KEY uk_member_ci (ci_hash),
  KEY ix_member_phone_hash (phone_hash),
  KEY ix_member_grade_code (grade_code),
  CONSTRAINT ck_member_account_member_id CHECK (REGEXP_LIKE(member_id, '^[a-z][a-z0-9]{3,19}$', 'c')),
  CONSTRAINT ck_member_account_password_hash CHECK (status = 'WITHDRAWN' OR password_hash IS NOT NULL),
  CONSTRAINT ck_member_account_nickname CHECK ((status = 'WITHDRAWN' AND nickname = CONCAT('deleted_', member_id)) OR (status <> 'WITHDRAWN' AND REGEXP_LIKE(nickname, '^[가-힣A-Za-z0-9_]{2,12}$', 'c') AND LEFT(nickname, 8) <> 'deleted_')),
  CONSTRAINT ck_member_account_gender_in CHECK (gender IN ('F', 'M')),
  CONSTRAINT ck_member_account_join_channel_in CHECK (join_channel IN ('PC_WEB', 'MOBILE_WEB', 'APP_IOS', 'APP_ANDROID')),
  CONSTRAINT ck_member_account_status_in CHECK (status IN ('ACTIVE', 'DORMANT', 'SUSPENDED', 'WITHDRAWN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원';

-- 회원 로그인 상태
CREATE TABLE member_login (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  last_login_at datetime NULL COMMENT '마지막 로그인일시',
  login_fail_count tinyint NOT NULL DEFAULT 0 COMMENT '연속 로그인 실패 횟수',
  locked_until datetime NULL COMMENT '로그인 잠금 해제일시',
  dormant_notice_sent_at datetime NULL COMMENT '회원 휴면 예정 안내일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id),
  KEY ix_member_login_last (last_login_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원 로그인 상태';

-- 회원 체형
CREATE TABLE member_body (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  height_cm smallint NULL COMMENT '회원 키(cm)',
  weight_kg smallint NULL COMMENT '회원 몸무게(kg)',
  top_size varchar(10) NULL COMMENT '회원 평소 상의 사이즈',
  bottom_size varchar(10) NULL COMMENT '회원 평소 하의 사이즈',
  shoe_size_mm smallint NULL COMMENT '회원 평소 신발 사이즈(mm)',
  is_review_public char(1) NOT NULL DEFAULT 'Y' COMMENT '체형 리뷰 공개 기본 여부',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id),
  CONSTRAINT ck_member_body_top_size_in CHECK (top_size IN ('XS', 'S', 'M', 'L', 'XL', 'XXL', 'FREE')),
  CONSTRAINT ck_member_body_is_review_public_yn CHECK (is_review_public IN ('Y', 'N'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원 체형';

-- 회원 환불 계좌
CREATE TABLE member_refund_account (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  bank_code char(3) NOT NULL COMMENT '은행 코드',
  account_no_enc varchar(255) NOT NULL COMMENT '환불 계좌번호(암호화)',
  account_holder varchar(50) NOT NULL COMMENT '환불 계좌 예금주',
  holder_verified_at datetime NULL COMMENT '환불 계좌 예금주 확인일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원 환불 계좌';

-- 회원 탈퇴 정보
CREATE TABLE member_withdrawal (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  withdraw_reason_type varchar(20) NOT NULL COMMENT '탈퇴 사유 유형',
  withdraw_free_text varchar(500) NULL COMMENT '탈퇴 시 직접 쓴 의견',
  ci_hash char(64) NULL COMMENT '회원 중복 가입 확인값(CI)',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id),
  KEY ix_member_withdrawal_reason (withdraw_reason_type),
  KEY ix_member_withdrawal_ci (ci_hash),
  CONSTRAINT ck_member_withdrawal_withdraw_reason_type_in CHECK (withdraw_reason_type IN ('LOW_USAGE', 'NO_PRODUCT', 'PRICE', 'DELIVERY', 'SERVICE', 'PRIVACY', 'REJOIN', 'ETC'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원 탈퇴 정보';

-- 소셜 로그인 계정
CREATE TABLE member_social_account (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  provider varchar(20) NOT NULL COMMENT '소셜 제공자',
  provider_user_id varchar(100) NOT NULL COMMENT '소셜 제공자 회원 식별값',
  provider_email varchar(100) NULL COMMENT '소셜 계정 이메일',
  refresh_token_enc varchar(1000) NULL COMMENT '소셜 연동 해제용 토큰(암호화)',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id, provider),
  UNIQUE KEY uk_member_social_account_provider (provider, provider_user_id),
  CONSTRAINT ck_member_social_account_provider_in CHECK (provider IN ('KAKAO', 'NAVER', 'FACEBOOK', 'INSTAGRAM', 'GOOGLE', 'APPLE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='소셜 로그인 계정';

-- 배송지
CREATE TABLE member_address (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  address_no smallint NOT NULL COMMENT '배송지 번호',
  address_name varchar(20) NULL COMMENT '배송지 이름',
  recipient_name varchar(50) NOT NULL COMMENT '배송지 받는 분 이름',
  recipient_phone_enc varchar(255) NOT NULL COMMENT '배송지 받는 분 연락처(암호화)',
  zipcode char(5) NOT NULL COMMENT '배송지 우편번호',
  address1 varchar(200) NOT NULL COMMENT '배송지 기본 주소',
  address2 varchar(200) NULL COMMENT '배송지 상세 주소',
  is_default char(1) NOT NULL DEFAULT 'N' COMMENT '기본 배송지 여부',
  delivery_request varchar(100) NULL COMMENT '배송지 배송 요청사항',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id, address_no),
  UNIQUE KEY ux_member_address_default ((CASE WHEN is_default = 'Y' THEN member_id END)),
  CONSTRAINT ck_member_address_is_default_yn CHECK (is_default IN ('Y', 'N'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='배송지';

-- 회원 선호 스타일
CREATE TABLE member_style (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  style_code varchar(30) NOT NULL COMMENT '스타일 코드',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id, style_code),
  KEY ix_member_style_style (style_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원 선호 스타일';

-- 스타일
CREATE TABLE style (
  style_code varchar(30) NOT NULL COMMENT '스타일 코드',
  style_name varchar(50) NOT NULL COMMENT '스타일 이름',
  image_url varchar(500) NULL COMMENT '이미지 주소',
  sort_order smallint NOT NULL DEFAULT 0 COMMENT '정렬 순서',
  is_active char(1) NOT NULL DEFAULT 'Y' COMMENT '사용 여부',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (style_code),
  UNIQUE KEY uk_style_name (style_name),
  CONSTRAINT ck_style_is_active_yn CHECK (is_active IN ('Y', 'N'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='스타일';

-- 회원 등급
CREATE TABLE member_grade (
  grade_code varchar(20) NOT NULL COMMENT '회원 등급 코드',
  grade_name varchar(30) NOT NULL COMMENT '회원 등급 이름',
  grade_level tinyint NOT NULL COMMENT '회원 등급 순서',
  min_score bigint NOT NULL COMMENT '회원 등급 최소 점수',
  point_rate decimal(4,2) NOT NULL COMMENT '회원 등급 구매 적립률(%)',
  slogan varchar(100) NULL COMMENT '회원 등급 소개 문구',
  is_active char(1) NOT NULL DEFAULT 'Y' COMMENT '사용 여부',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (grade_code),
  UNIQUE KEY uk_member_grade_level (grade_level),
  UNIQUE KEY uk_member_grade_min_score (min_score),
  CONSTRAINT ck_member_grade_is_active_yn CHECK (is_active IN ('Y', 'N'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원 등급';

-- 회원 등급 혜택
CREATE TABLE member_grade_benefit (
  grade_code varchar(20) NOT NULL COMMENT '회원 등급 코드',
  benefit_no smallint NOT NULL COMMENT '회원 등급 혜택 번호',
  benefit_type varchar(20) NOT NULL COMMENT '혜택 유형',
  title varchar(100) NOT NULL COMMENT '회원 등급 혜택 제목',
  description varchar(500) NULL COMMENT '설명',
  sort_order smallint NOT NULL DEFAULT 0 COMMENT '회원 등급 혜택 표시 순서',
  is_active char(1) NOT NULL DEFAULT 'Y' COMMENT '사용 여부',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (grade_code, benefit_no),
  CONSTRAINT ck_member_grade_benefit_benefit_type_in CHECK (benefit_type IN ('COUPON', 'POINT', 'EXCHANGE', 'PARTNER', 'CS', 'EVENT')),
  CONSTRAINT ck_member_grade_benefit_is_active_yn CHECK (is_active IN ('Y', 'N'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원 등급 혜택';

-- 회원 등급 이력
CREATE TABLE member_grade_history (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  history_no int NOT NULL COMMENT '이력 번호',
  prev_grade_code varchar(20) NULL COMMENT '이전 회원 등급 코드',
  grade_code varchar(20) NOT NULL COMMENT '회원 등급 코드',
  change_type varchar(20) NOT NULL COMMENT '변경 유형',
  reason varchar(200) NULL COMMENT '변경 사유',
  purchase_score bigint NOT NULL DEFAULT 0 COMMENT '회원 구매 금액 점수',
  activity_score bigint NOT NULL DEFAULT 0 COMMENT '회원 활동포인트 점수',
  total_score bigint NOT NULL DEFAULT 0 COMMENT '회원 등급 점수 합계',
  score_from date NULL COMMENT '등급 점수 산정 시작일',
  score_to date NULL COMMENT '등급 점수 산정 종료일',
  applied_at datetime NOT NULL COMMENT '회원 등급 적용일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id, history_no),
  KEY ix_member_grade_history_grade (grade_code),
  KEY ix_member_grade_history_prev (prev_grade_code),
  KEY ix_member_grade_history_applied (applied_at),
  CONSTRAINT ck_member_grade_history_change_type_in CHECK (change_type IN ('JOIN', 'MONTHLY', 'PROMOTION', 'ADMIN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원 등급 이력';

-- 회원 상태 이력
CREATE TABLE member_status_history (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  history_no smallint NOT NULL COMMENT '이력 번호',
  prev_status varchar(20) NULL COMMENT '이전 상태',
  status varchar(20) NOT NULL COMMENT '상태',
  suspended_until datetime NULL COMMENT '정지 종료일시',
  actor_type varchar(20) NOT NULL COMMENT '처리 주체 유형',
  reason varchar(200) NULL COMMENT '변경 사유',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id, history_no),
  KEY ix_member_status_history_status (status, created_at),
  CONSTRAINT ck_member_status_history_prev_status_in CHECK (prev_status IN ('ACTIVE', 'DORMANT', 'SUSPENDED', 'WITHDRAWN')),
  CONSTRAINT ck_member_status_history_status_in CHECK (status IN ('ACTIVE', 'DORMANT', 'SUSPENDED', 'WITHDRAWN')),
  CONSTRAINT ck_member_status_history_suspended_until CHECK (status = 'SUSPENDED' OR suspended_until IS NULL),
  CONSTRAINT ck_member_status_history_actor_type_in CHECK (actor_type IN ('CUSTOMER', 'ADMIN', 'SYSTEM'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원 상태 이력';

-- 로그인 기록
CREATE TABLE member_login_history (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  login_no int NOT NULL COMMENT '로그인 번호',
  login_method varchar(20) NOT NULL COMMENT '로그인 수단',
  login_result_type varchar(20) NOT NULL COMMENT '로그인 결과 유형',
  login_channel varchar(20) NOT NULL COMMENT '로그인 경로',
  ip_address varchar(45) NOT NULL COMMENT '접속 IP',
  user_agent varchar(500) NULL COMMENT '접속 환경',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id, login_no),
  KEY ix_member_login_history_created (created_at),
  KEY ix_member_login_history_ip (ip_address, created_at),
  CONSTRAINT ck_member_login_history_login_method_in CHECK (login_method IN ('PASSWORD', 'KAKAO', 'NAVER', 'FACEBOOK', 'INSTAGRAM', 'GOOGLE', 'APPLE', 'AUTO_LOGIN')),
  CONSTRAINT ck_member_login_history_login_result_type_in CHECK (login_result_type IN ('SUCCESS', 'WRONG_PASSWORD', 'LOCKED', 'DORMANT', 'SUSPENDED')),
  CONSTRAINT ck_member_login_history_login_channel_in CHECK (login_channel IN ('PC_WEB', 'MOBILE_WEB', 'APP_IOS', 'APP_ANDROID'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='로그인 기록';

-- 회원 세션
CREATE TABLE member_session (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  session_no int NOT NULL COMMENT '세션 번호',
  refresh_token_hash char(64) NOT NULL COMMENT '리프레시 토큰 검색값',
  login_channel varchar(20) NOT NULL COMMENT '로그인 경로',
  device_name varchar(100) NULL COMMENT '기기 이름',
  ip_address varchar(45) NOT NULL COMMENT '접속 IP',
  last_used_at datetime NOT NULL COMMENT '마지막 사용일시',
  expires_at datetime NOT NULL COMMENT '만료일시',
  revoked_at datetime NULL COMMENT '폐기일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id, session_no),
  UNIQUE KEY uk_member_session_token (refresh_token_hash),
  KEY ix_member_session_expires (expires_at),
  CONSTRAINT ck_member_session_login_channel_in CHECK (login_channel IN ('PC_WEB', 'MOBILE_WEB', 'APP_IOS', 'APP_ANDROID'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원 세션';

-- 회원 인증 토큰
CREATE TABLE member_token (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  token_no int NOT NULL COMMENT '토큰 번호',
  token_type varchar(20) NOT NULL COMMENT '토큰 유형',
  token_hash char(64) NOT NULL COMMENT '토큰 검색값',
  new_email varchar(100) NULL COMMENT '변경할 이메일',
  expires_at datetime NOT NULL COMMENT '만료일시',
  used_at datetime NULL COMMENT '사용일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id, token_no),
  UNIQUE KEY uk_member_token_hash (token_hash),
  KEY ix_member_token_expires (expires_at),
  CONSTRAINT ck_member_token_token_type_in CHECK (token_type IN ('EMAIL_VERIFY', 'PASSWORD_RESET', 'EMAIL_CHANGE', 'DORMANT_RELEASE')),
  CONSTRAINT ck_member_token_new_email CHECK ((token_type = 'EMAIL_CHANGE') = (new_email IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원 인증 토큰';

-- 비밀번호 이력
CREATE TABLE member_password_history (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  history_no smallint NOT NULL COMMENT '이력 번호',
  password_hash varchar(255) NOT NULL COMMENT '비밀번호(해시)',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id, history_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='비밀번호 이력';

-- 약관
CREATE TABLE terms (
  terms_type varchar(30) NOT NULL COMMENT '약관 유형',
  version smallint NOT NULL COMMENT '약관 버전',
  terms_name varchar(100) NOT NULL COMMENT '약관 이름',
  agree_point_type varchar(20) NOT NULL COMMENT '동의 시점 유형',
  is_required char(1) NOT NULL COMMENT '필수 여부',
  terms_content mediumtext NOT NULL COMMENT '약관 본문',
  announced_at datetime NULL COMMENT '공지일시',
  effective_at datetime NOT NULL COMMENT '시행일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (terms_type, version),
  KEY ix_terms_point (agree_point_type, effective_at),
  CONSTRAINT ck_terms_terms_type_in CHECK (terms_type IN ('SERVICE', 'PRIVACY', 'AGE_14', 'MARKETING', 'SIZE_RECOMMEND', 'ORDER_PURCHASE', 'ORDER_SELLER_PRIVACY', 'ORDER_GUEST_PRIVACY')),
  CONSTRAINT ck_terms_agree_point_type_in CHECK (agree_point_type IN ('JOIN', 'ORDER', 'GUEST_ORDER')),
  CONSTRAINT ck_terms_is_required_yn CHECK (is_required IN ('Y', 'N'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='약관';

-- 회원 약관 동의
CREATE TABLE member_terms_agreement (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  agreement_no int NOT NULL COMMENT '동의 번호',
  terms_type varchar(30) NOT NULL COMMENT '약관 유형',
  version smallint NOT NULL COMMENT '약관 버전',
  is_agreed char(1) NOT NULL COMMENT '동의 여부',
  ip_address varchar(45) NOT NULL COMMENT '접속 IP',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id, agreement_no),
  KEY ix_member_terms_agreement_type (member_id, terms_type, agreement_no),
  KEY ix_member_terms_agreement_terms (terms_type, version),
  CONSTRAINT ck_member_terms_agreement_terms_type_in CHECK (terms_type IN ('SERVICE', 'PRIVACY', 'AGE_14', 'MARKETING', 'SIZE_RECOMMEND', 'ORDER_PURCHASE', 'ORDER_SELLER_PRIVACY', 'ORDER_GUEST_PRIVACY')),
  CONSTRAINT ck_member_terms_agreement_is_agreed_yn CHECK (is_agreed IN ('Y', 'N'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원 약관 동의';

-- 회원 알림 설정
CREATE TABLE member_notification_setting (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  is_sms_marketing char(1) NOT NULL DEFAULT 'N' COMMENT '문자 광고 수신 여부',
  is_email_marketing char(1) NOT NULL DEFAULT 'N' COMMENT '이메일 광고 수신 여부',
  is_push_marketing char(1) NOT NULL DEFAULT 'N' COMMENT '앱 푸시 광고 수신 여부',
  is_night_push_marketing char(1) NOT NULL DEFAULT 'N' COMMENT '야간 광고 푸시 수신 여부',
  marketing_agreed_at datetime NULL COMMENT '마케팅 수신 동의일시',
  marketing_notice_sent_at datetime NULL COMMENT '수신 동의 확인 안내일시',
  is_like_alert char(1) NOT NULL DEFAULT 'Y' COMMENT '찜 알림 수신 여부',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id),
  KEY ix_member_notification_marketing (marketing_agreed_at),
  CONSTRAINT ck_member_notification_setting_is_sms_marketing_yn CHECK (is_sms_marketing IN ('Y', 'N')),
  CONSTRAINT ck_member_notification_setting_is_email_marketing_yn CHECK (is_email_marketing IN ('Y', 'N')),
  CONSTRAINT ck_member_notification_setting_is_push_marketing_yn CHECK (is_push_marketing IN ('Y', 'N')),
  CONSTRAINT ck_member_notification_setting_is_night_push_marketing_yn CHECK (is_night_push_marketing IN ('Y', 'N')),
  CONSTRAINT ck_member_notification_setting_is_night_push_marketing CHECK (is_night_push_marketing = 'N' OR is_push_marketing = 'Y'),
  CONSTRAINT ck_member_notification_setting_is_like_alert_yn CHECK (is_like_alert IN ('Y', 'N'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원 알림 설정';

-- 입점사
CREATE TABLE seller (
  seller_id varchar(30) NOT NULL COMMENT '입점사 아이디',
  seller_name varchar(100) NOT NULL COMMENT '입점사 이름',
  ceo_name varchar(50) NOT NULL COMMENT '대표자 이름',
  biz_reg_no char(10) NOT NULL COMMENT '사업자등록번호',
  mail_order_no varchar(30) NULL COMMENT '통신판매업 신고번호',
  tax_type varchar(10) NOT NULL COMMENT '과세 유형',
  biz_zipcode char(5) NOT NULL COMMENT '사업장 우편번호',
  biz_address1 varchar(200) NOT NULL COMMENT '사업장 기본 주소',
  biz_address2 varchar(200) NULL COMMENT '사업장 상세 주소',
  cs_phone varchar(30) NOT NULL COMMENT '고객센터 전화번호',
  cs_email varchar(100) NOT NULL COMMENT '고객센터 이메일',
  contract_start_date date NOT NULL COMMENT '계약 시작일',
  status varchar(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '상태',
  terminated_at datetime NULL COMMENT '계약 해지일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (seller_id),
  UNIQUE KEY uk_seller_biz_reg_no (biz_reg_no),
  KEY ix_seller_status (status),
  CONSTRAINT ck_seller_tax_type_in CHECK (tax_type IN ('GENERAL', 'SIMPLE', 'EXEMPT')),
  CONSTRAINT ck_seller_status_in CHECK (status IN ('ACTIVE', 'SUSPENDED', 'TERMINATED')),
  CONSTRAINT ck_seller_terminated_at CHECK ((status = 'TERMINATED') = (terminated_at IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='입점사';

-- 입점사 상태 이력
CREATE TABLE seller_status_history (
  seller_id varchar(30) NOT NULL COMMENT '입점사 아이디',
  history_no smallint NOT NULL COMMENT '이력 번호',
  prev_status varchar(20) NULL COMMENT '이전 상태',
  status varchar(20) NOT NULL COMMENT '상태',
  actor_type varchar(20) NOT NULL COMMENT '처리 주체 유형',
  reason varchar(200) NULL COMMENT '변경 사유',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (seller_id, history_no),
  CONSTRAINT ck_seller_status_history_prev_status_in CHECK (prev_status IN ('ACTIVE', 'SUSPENDED', 'TERMINATED')),
  CONSTRAINT ck_seller_status_history_status_in CHECK (status IN ('ACTIVE', 'SUSPENDED', 'TERMINATED')),
  CONSTRAINT ck_seller_status_history_actor_type_in CHECK (actor_type IN ('ADMIN', 'SYSTEM')),
  CONSTRAINT ck_seller_status_history_reason CHECK (actor_type <> 'ADMIN' OR reason IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='입점사 상태 이력';

-- 브랜드
CREATE TABLE brand (
  brand_id varchar(30) NOT NULL COMMENT '브랜드 아이디',
  seller_id varchar(30) NOT NULL COMMENT '입점사 아이디',
  brand_name_ko varchar(100) NOT NULL COMMENT '브랜드 한글명',
  brand_name_en varchar(100) NOT NULL COMMENT '브랜드 영문명',
  brand_type varchar(20) NOT NULL COMMENT '브랜드 유형',
  logo_url varchar(500) NULL COMMENT '로고 이미지',
  banner_image_url varchar(500) NULL COMMENT '배너 이미지',
  description varchar(1000) NULL COMMENT '소개',
  as_manager_name varchar(100) NOT NULL COMMENT 'A/S 책임자 이름',
  as_phone varchar(30) NOT NULL COMMENT 'A/S 전화번호',
  quality_warranty varchar(500) NOT NULL COMMENT '품질보증기준',
  status varchar(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '상태',
  closed_at datetime NULL COMMENT '퇴점일시',
  like_count int NOT NULL DEFAULT 0 COMMENT '찜 수',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (brand_id),
  UNIQUE KEY uk_brand_name_en (brand_name_en),
  KEY ix_brand_status (status),
  KEY ix_brand_seller (seller_id),
  UNIQUE KEY uk_brand_seller (brand_id, seller_id),
  CONSTRAINT ck_brand_brand_type_in CHECK (brand_type IN ('DESIGNER', 'OWN', 'IMPORT')),
  CONSTRAINT ck_brand_status_in CHECK (status IN ('ACTIVE', 'PAUSED', 'CLOSED')),
  CONSTRAINT ck_brand_like_count CHECK (like_count >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='브랜드';

-- 브랜드 상태 이력
CREATE TABLE brand_status_history (
  brand_id varchar(30) NOT NULL COMMENT '브랜드 아이디',
  history_no smallint NOT NULL COMMENT '이력 번호',
  prev_status varchar(20) NULL COMMENT '이전 상태',
  status varchar(20) NOT NULL COMMENT '상태',
  actor_type varchar(20) NOT NULL COMMENT '처리 주체 유형',
  reason varchar(200) NULL COMMENT '변경 사유',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (brand_id, history_no),
  CONSTRAINT ck_brand_status_history_prev_status_in CHECK (prev_status IN ('ACTIVE', 'PAUSED', 'CLOSED')),
  CONSTRAINT ck_brand_status_history_status_in CHECK (status IN ('ACTIVE', 'PAUSED', 'CLOSED')),
  CONSTRAINT ck_brand_status_history_actor_type_in CHECK (actor_type IN ('BRAND', 'ADMIN', 'SYSTEM')),
  CONSTRAINT ck_brand_status_history_reason CHECK (actor_type <> 'ADMIN' OR reason IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='브랜드 상태 이력';

-- 브랜드 찜
CREATE TABLE brand_like (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  brand_id varchar(30) NOT NULL COMMENT '브랜드 아이디',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id, brand_id),
  KEY ix_brand_like_member (member_id, created_at),
  KEY ix_brand_like_brand (brand_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='브랜드 찜';

-- 브랜드 관리자
CREATE TABLE brand_user (
  brand_user_id varchar(20) NOT NULL COMMENT '브랜드 관리자 아이디',
  seller_id varchar(30) NOT NULL COMMENT '입점사 아이디',
  password_hash varchar(255) NULL COMMENT '비밀번호(해시)',
  brand_user_name varchar(50) NOT NULL COMMENT '브랜드 관리자 이름',
  email varchar(100) NOT NULL COMMENT '이메일',
  brand_user_phone_enc varchar(255) NULL COMMENT '브랜드 관리자 휴대폰 번호(암호화)',
  brand_user_phone_hash char(64) NULL COMMENT '브랜드 관리자 휴대폰 번호 검색값',
  role_type varchar(20) NOT NULL DEFAULT 'STAFF' COMMENT '권한 유형',
  status varchar(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '상태',
  retired_at datetime NULL COMMENT '퇴사일시',
  password_changed_at datetime NOT NULL COMMENT '비밀번호 변경일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (brand_user_id),
  KEY ix_brand_user_seller (seller_id),
  UNIQUE KEY uk_brand_user_email (email),
  KEY ix_brand_user_phone_hash (brand_user_phone_hash),
  UNIQUE KEY uk_brand_user_seller (brand_user_id, seller_id),
  CONSTRAINT ck_brand_user_brand_user_id CHECK (REGEXP_LIKE(brand_user_id, '^[a-z][a-z0-9_]{3,19}$', 'c')),
  CONSTRAINT ck_brand_user_password_hash CHECK (status = 'RETIRED' OR (password_hash IS NOT NULL AND brand_user_phone_enc IS NOT NULL)),
  CONSTRAINT ck_brand_user_role_type_in CHECK (role_type IN ('MASTER', 'STAFF')),
  CONSTRAINT ck_brand_user_status_in CHECK (status IN ('ACTIVE', 'SUSPENDED', 'RETIRED')),
  CONSTRAINT ck_brand_user_retired_at CHECK ((status = 'RETIRED') = (retired_at IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='브랜드 관리자';

-- 브랜드 관리자 로그인 상태
CREATE TABLE brand_user_login (
  brand_user_id varchar(20) NOT NULL COMMENT '브랜드 관리자 아이디',
  last_login_at datetime NULL COMMENT '마지막 로그인일시',
  login_fail_count tinyint NOT NULL DEFAULT 0 COMMENT '연속 로그인 실패 횟수',
  locked_until datetime NULL COMMENT '로그인 잠금 해제일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (brand_user_id),
  KEY ix_brand_user_login_last (last_login_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='브랜드 관리자 로그인 상태';

-- 브랜드 관리자 세션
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

-- 브랜드 관리자 담당 브랜드
CREATE TABLE brand_user_brand (
  brand_user_id varchar(20) NOT NULL COMMENT '브랜드 관리자 아이디',
  brand_id varchar(30) NOT NULL COMMENT '브랜드 아이디',
  seller_id varchar(30) NOT NULL COMMENT '입점사 아이디',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (brand_user_id, brand_id),
  KEY ix_brand_user_brand_user (brand_user_id, seller_id),
  KEY ix_brand_user_brand_brand (brand_id, seller_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='브랜드 관리자 담당 브랜드';

-- 브랜드 관리자 접속 기록
CREATE TABLE brand_user_access_log (
  brand_user_id varchar(20) NOT NULL COMMENT '브랜드 관리자 아이디',
  log_no int NOT NULL COMMENT '기록 번호',
  access_type varchar(20) NOT NULL COMMENT '수행 업무 유형',
  order_no varchar(20) NULL COMMENT '주문 번호',
  access_detail varchar(500) NULL COMMENT '수행 내용',
  ip_address varchar(45) NOT NULL COMMENT '접속 IP',
  user_agent varchar(500) NULL COMMENT '접속 환경',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (brand_user_id, log_no),
  KEY ix_brand_user_access_log_order (order_no),
  KEY ix_brand_user_access_log_created (created_at),
  KEY ix_brand_user_access_log_type (access_type, created_at),
  CONSTRAINT ck_brand_user_access_log_access_type_in CHECK (access_type IN ('LOGIN', 'LOGIN_FAIL', 'VIEW', 'DOWNLOAD', 'UPDATE')),
  CONSTRAINT ck_brand_user_access_log_access_detail CHECK (access_type <> 'DOWNLOAD' OR access_detail IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='브랜드 관리자 접속 기록';

-- 브랜드 배송 정책
CREATE TABLE brand_shipping_policy (
  brand_id varchar(30) NOT NULL COMMENT '브랜드 아이디',
  base_shipping_fee bigint NOT NULL DEFAULT 0 COMMENT '기본 배송비',
  free_shipping_min_amount bigint NULL COMMENT '무료 배송 기준 금액',
  jeju_extra_fee bigint NOT NULL DEFAULT 0 COMMENT '제주 추가 배송비',
  remote_extra_fee bigint NOT NULL DEFAULT 0 COMMENT '도서산간 추가 배송비',
  return_shipping_fee bigint NOT NULL DEFAULT 0 COMMENT '반품 배송비',
  exchange_shipping_fee bigint NOT NULL DEFAULT 0 COMMENT '교환 배송비',
  return_zipcode char(5) NOT NULL COMMENT '반품 우편번호',
  return_address1 varchar(200) NOT NULL COMMENT '반품 기본 주소',
  return_address2 varchar(200) NULL COMMENT '반품 상세 주소',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (brand_id),
  CONSTRAINT ck_brand_shipping_policy_base_shipping_fee CHECK (base_shipping_fee >= 0),
  CONSTRAINT ck_brand_shipping_policy_free_shipping_min_amount CHECK (free_shipping_min_amount IS NULL OR free_shipping_min_amount > 0),
  CONSTRAINT ck_brand_shipping_policy_jeju_extra_fee CHECK (jeju_extra_fee >= 0),
  CONSTRAINT ck_brand_shipping_policy_remote_extra_fee CHECK (remote_extra_fee >= 0),
  CONSTRAINT ck_brand_shipping_policy_return_shipping_fee CHECK (return_shipping_fee >= 0),
  CONSTRAINT ck_brand_shipping_policy_exchange_shipping_fee CHECK (exchange_shipping_fee >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='브랜드 배송 정책';

-- 추가 배송비 지역 우편번호
CREATE TABLE shipping_extra_zipcode (
  zipcode char(5) NOT NULL COMMENT '배송지 우편번호',
  area_type varchar(10) NOT NULL COMMENT '지역 유형',
  area_name varchar(100) NOT NULL COMMENT '지역 이름',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (zipcode),
  KEY ix_shipping_extra_zipcode_type (area_type),
  CONSTRAINT ck_shipping_extra_zipcode_area_type_in CHECK (area_type IN ('JEJU', 'REMOTE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='추가 배송비 지역 우편번호';

-- 정산
CREATE TABLE settlement (
  seller_id varchar(30) NOT NULL COMMENT '입점사 아이디',
  settle_ym char(6) NOT NULL COMMENT '정산 월',
  product_amount bigint NOT NULL DEFAULT 0 COMMENT '상품 금액',
  brand_burden_amount bigint NOT NULL DEFAULT 0 COMMENT '브랜드 부담 금액',
  commission_amount bigint NOT NULL DEFAULT 0 COMMENT '수수료',
  commission_vat_amount bigint NOT NULL DEFAULT 0 COMMENT '수수료 부가세',
  shipping_fee bigint NOT NULL DEFAULT 0 COMMENT '배송비',
  adjust_amount bigint NOT NULL DEFAULT 0 COMMENT '조정 금액',
  settle_amount bigint NOT NULL COMMENT '정산 금액',
  status varchar(20) NOT NULL DEFAULT 'CALCULATED' COMMENT '상태',
  settle_confirmed_at datetime NULL COMMENT '정산 확정일시',
  hold_reason varchar(200) NULL COMMENT '보류 사유',
  pay_due_date date NOT NULL COMMENT '지급 예정일',
  payout_at datetime NULL COMMENT '지급일시',
  bank_code char(3) NULL COMMENT '은행 코드',
  settle_account_no_enc varchar(255) NULL COMMENT '정산 계좌번호(암호화)',
  settle_account_holder varchar(50) NULL COMMENT '정산 계좌 예금주',
  tax_invoice_no varchar(30) NULL COMMENT '세금계산서 승인번호',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (seller_id, settle_ym),
  KEY ix_settlement_ym (settle_ym, status),
  KEY ix_settlement_pay (status, pay_due_date),
  CONSTRAINT ck_settlement_settle_ym CHECK (settle_ym REGEXP '^[0-9]{4}(0[1-9]|1[0-2])$'),
  CONSTRAINT ck_settlement_settle_amount CHECK (settle_amount = product_amount - brand_burden_amount - commission_amount - commission_vat_amount + shipping_fee + adjust_amount),
  CONSTRAINT ck_settlement_status_in CHECK (status IN ('CALCULATED', 'CONFIRMED', 'PAID', 'HELD')),
  CONSTRAINT ck_settlement_settle_confirmed_at CHECK (status IN ('CALCULATED', 'HELD') OR settle_confirmed_at IS NOT NULL),
  CONSTRAINT ck_settlement_hold_reason CHECK (status <> 'HELD' OR hold_reason IS NOT NULL),
  CONSTRAINT ck_settlement_payout_at CHECK ((status = 'PAID') = (payout_at IS NOT NULL)),
  CONSTRAINT ck_settlement_bank_code CHECK (status <> 'PAID' OR (bank_code IS NOT NULL AND settle_account_no_enc IS NOT NULL AND settle_account_holder IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='정산';

-- 정산 상세
CREATE TABLE settlement_item (
  seller_id varchar(30) NOT NULL COMMENT '입점사 아이디',
  settle_ym char(6) NOT NULL COMMENT '정산 월',
  settle_item_no int NOT NULL COMMENT '정산 상세 번호',
  settle_item_type varchar(20) NOT NULL COMMENT '정산 상세 유형',
  brand_id varchar(30) NOT NULL COMMENT '브랜드 아이디',
  order_no varchar(20) NULL COMMENT '주문 번호',
  item_no smallint NULL COMMENT '주문 상세 번호',
  claim_no smallint NULL COMMENT '반품·교환 신청 번호',
  cancel_payment_no smallint NULL COMMENT '취소 결제 번호',
  quantity smallint NULL COMMENT '수량',
  commission_rate decimal(5,2) NULL COMMENT '수수료율',
  product_amount bigint NOT NULL DEFAULT 0 COMMENT '상품 금액',
  brand_burden_amount bigint NOT NULL DEFAULT 0 COMMENT '브랜드 부담 금액',
  commission_amount bigint NOT NULL DEFAULT 0 COMMENT '수수료',
  commission_vat_amount bigint NOT NULL DEFAULT 0 COMMENT '수수료 부가세',
  shipping_fee bigint NOT NULL DEFAULT 0 COMMENT '배송비',
  adjust_amount bigint NOT NULL DEFAULT 0 COMMENT '조정 금액',
  settle_amount bigint NOT NULL COMMENT '정산 금액',
  reason varchar(200) NULL COMMENT '변경 사유',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (seller_id, settle_ym, settle_item_no),
  UNIQUE KEY ux_settlement_item_once ((CASE WHEN settle_item_type IN ('SALE', 'SHIPPING') THEN CONCAT(settle_item_type, ':', order_no, ':', COALESCE(item_no, brand_id)) END)),
  KEY ix_settlement_item_brand (brand_id, seller_id),
  KEY ix_settlement_item_order_item (order_no, item_no, brand_id),
  KEY ix_settlement_item_order_brand (order_no, brand_id),
  KEY ix_settlement_item_claim (order_no, claim_no, brand_id),
  KEY ix_settlement_item_cancel (order_no, cancel_payment_no),
  CONSTRAINT ck_settlement_item_settle_item_type_in CHECK (settle_item_type IN ('SALE', 'REFUND', 'SHIPPING', 'CLAIM_FEE', 'ADJUST')),
  CONSTRAINT ck_settlement_item_item_no CHECK ((settle_item_type IN ('SALE', 'REFUND')) = (item_no IS NOT NULL)),
  CONSTRAINT ck_settlement_item_claim_no CHECK ((settle_item_type = 'CLAIM_FEE') = (claim_no IS NOT NULL)),
  CONSTRAINT ck_settlement_item_cancel_payment_no CHECK ((settle_item_type = 'REFUND') = (cancel_payment_no IS NOT NULL)),
  CONSTRAINT ck_settlement_item_commission_rate CHECK (commission_rate BETWEEN 0 AND 100),
  CONSTRAINT ck_settlement_item_settle_amount CHECK (settle_amount = product_amount - brand_burden_amount - commission_amount - commission_vat_amount + shipping_fee + adjust_amount),
  CONSTRAINT ck_settlement_item_reason CHECK (settle_item_type <> 'ADJUST' OR reason IS NOT NULL),
  CONSTRAINT ck_settlement_item_t CHECK (settle_item_type = 'ADJUST' OR order_no IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='정산 상세';

-- 입점사 수수료율
CREATE TABLE seller_commission (
  seller_id varchar(30) NOT NULL COMMENT '입점사 아이디',
  applied_from date NOT NULL COMMENT '적용 시작일',
  commission_rate decimal(5,2) NOT NULL COMMENT '수수료율',
  reason varchar(200) NULL COMMENT '변경 사유',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (seller_id, applied_from),
  CONSTRAINT ck_seller_commission_commission_rate CHECK (commission_rate BETWEEN 0 AND 100)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='입점사 수수료율';

-- 입점사 정산 계좌
CREATE TABLE seller_settle_account (
  seller_id varchar(30) NOT NULL COMMENT '입점사 아이디',
  bank_code char(3) NOT NULL COMMENT '은행 코드',
  settle_account_no_enc varchar(255) NOT NULL COMMENT '정산 계좌번호(암호화)',
  settle_account_holder varchar(50) NOT NULL COMMENT '정산 계좌 예금주',
  settle_holder_verified_at datetime NULL COMMENT '정산 계좌 예금주 확인일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (seller_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='입점사 정산 계좌';

-- 브랜드 매출 목표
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

-- 상품
CREATE TABLE product (
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  brand_id varchar(30) NOT NULL COMMENT '브랜드 아이디',
  category_code varchar(30) NOT NULL COMMENT '카테고리 코드',
  style_no varchar(50) NULL COMMENT '브랜드 품번',
  gender varchar(10) NOT NULL COMMENT '성별',
  list_image_url varchar(500) NULL COMMENT '목록 이미지',
  product_name varchar(200) NOT NULL COMMENT '상품 이름',
  list_price bigint NOT NULL COMMENT '정가',
  sale_price bigint NOT NULL COMMENT '판매가',
  is_exclusive char(1) NOT NULL DEFAULT 'N' COMMENT '단독 여부',
  inspect_status varchar(20) NOT NULL DEFAULT 'PENDING' COMMENT '검수 상태',
  inspect_approved_at datetime NULL COMMENT '검수 승인일시',
  status varchar(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '상태',
  sale_started_at datetime NOT NULL COMMENT '판매 시작일시',
  ended_at datetime NULL COMMENT '판매 종료일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (product_code),
  KEY ix_product_brand (brand_id, status, sale_started_at),
  KEY ix_product_category (category_code, status, sale_started_at),
  KEY ix_product_inspect (inspect_status, created_at),
  UNIQUE KEY uk_product_brand_style (brand_id, style_no),
  CONSTRAINT ck_product_gender_in CHECK (gender IN ('WOMEN', 'MEN', 'UNISEX')),
  CONSTRAINT ck_product_sale_price CHECK (sale_price <= list_price),
  CONSTRAINT ck_product_is_exclusive_yn CHECK (is_exclusive IN ('Y', 'N')),
  CONSTRAINT ck_product_inspect_status_in CHECK (inspect_status IN ('PENDING', 'APPROVED', 'REJECTED')),
  CONSTRAINT ck_product_inspect_approved_at CHECK ((inspect_status = 'APPROVED') = (inspect_approved_at IS NOT NULL)),
  CONSTRAINT ck_product_status_in CHECK (status IN ('ACTIVE', 'PAUSED', 'ENDED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='상품';

-- 상품 상세
CREATE TABLE product_detail (
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  detail_html mediumtext NOT NULL COMMENT '상세 본문',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (product_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='상품 상세';

-- 상품 집계
CREATE TABLE product_stat (
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  like_count int NOT NULL DEFAULT 0 COMMENT '찜 수',
  review_count int NOT NULL DEFAULT 0 COMMENT '리뷰 수',
  rating_sum int NOT NULL DEFAULT 0 COMMENT '별점 합계',
  rating_avg decimal(2,1) NOT NULL DEFAULT 0 COMMENT '평균 별점',
  size_small_count int NOT NULL DEFAULT 0 COMMENT '작아요 수',
  size_true_count int NOT NULL DEFAULT 0 COMMENT '정사이즈 수',
  size_large_count int NOT NULL DEFAULT 0 COMMENT '커요 수',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (product_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='상품 집계';

-- 상품 검수 이력
CREATE TABLE product_inspect_history (
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  history_no smallint NOT NULL COMMENT '이력 번호',
  action_type varchar(20) NOT NULL COMMENT '처리 유형',
  actor_type varchar(20) NOT NULL COMMENT '처리 주체 유형',
  reason varchar(200) NULL COMMENT '변경 사유',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (product_code, history_no),
  CONSTRAINT ck_product_inspect_history_action_type_in CHECK (action_type IN ('REQUEST', 'APPROVE', 'REJECT')),
  CONSTRAINT ck_product_inspect_history_action_type CHECK ((action_type = 'REQUEST') = (actor_type = 'BRAND')),
  CONSTRAINT ck_product_inspect_history_actor_type_in CHECK (actor_type IN ('BRAND', 'ADMIN')),
  CONSTRAINT ck_product_inspect_history_reason CHECK (action_type <> 'REJECT' OR reason IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='상품 검수 이력';

-- 상품 컬러
CREATE TABLE product_color (
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  color_no smallint NOT NULL COMMENT '컬러 번호',
  brand_color_name varchar(50) NOT NULL COMMENT '브랜드 색상 이름',
  color_code varchar(20) NOT NULL COMMENT '표준 색상 코드',
  sort_order smallint NOT NULL DEFAULT 0 COMMENT '정렬 순서',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (product_code, color_no),
  KEY ix_product_color_std (color_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='상품 컬러';

-- 상품 사이즈
CREATE TABLE product_size (
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  size_no smallint NOT NULL COMMENT '사이즈 번호',
  size_label varchar(20) NOT NULL COMMENT '사이즈',
  sort_order smallint NOT NULL DEFAULT 0 COMMENT '정렬 순서',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (product_code, size_no),
  UNIQUE KEY uk_product_size_label (product_code, size_label)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='상품 사이즈';

-- 상품 옵션
CREATE TABLE product_option (
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  option_no smallint NOT NULL COMMENT '옵션 번호',
  color_no smallint NOT NULL COMMENT '컬러 번호',
  size_no smallint NOT NULL COMMENT '사이즈 번호',
  extra_price bigint NOT NULL DEFAULT 0 COMMENT '추가 금액',
  status varchar(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '상태',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (product_code, option_no),
  UNIQUE KEY uk_product_option_color_size (product_code, color_no, size_no),
  KEY ix_product_option_size (product_code, size_no),
  CONSTRAINT ck_product_option_status_in CHECK (status IN ('ACTIVE', 'PAUSED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='상품 옵션';

-- 상품 갤러리 이미지
CREATE TABLE product_image (
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  image_no smallint NOT NULL COMMENT '이미지 번호',
  color_no smallint NULL COMMENT '컬러 번호',
  image_type varchar(20) NOT NULL COMMENT '이미지 유형',
  image_url varchar(500) NOT NULL COMMENT '이미지 주소',
  sort_order smallint NOT NULL DEFAULT 0 COMMENT '정렬 순서',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (product_code, image_no),
  KEY ix_product_image_color (product_code, color_no),
  CONSTRAINT ck_product_image_image_type_in CHECK (image_type IN ('MAIN', 'SUB'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='상품 갤러리 이미지';

-- 상품 라벨 이미지
CREATE TABLE product_label_image (
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  image_no smallint NOT NULL COMMENT '이미지 번호',
  image_url varchar(500) NOT NULL COMMENT '이미지 주소',
  sort_order smallint NOT NULL DEFAULT 0 COMMENT '정렬 순서',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (product_code, image_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='상품 라벨 이미지';

-- 상품 소재
CREATE TABLE product_material (
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  part_type varchar(20) NOT NULL COMMENT '부위 유형',
  material_code varchar(30) NOT NULL COMMENT '표준 소재 코드',
  ratio decimal(5,2) NULL COMMENT '혼용률',
  sort_order smallint NOT NULL DEFAULT 0 COMMENT '정렬 순서',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (product_code, part_type, material_code),
  KEY ix_product_material_code (material_code),
  CONSTRAINT ck_product_material_part_type_in CHECK (part_type IN ('OUTER', 'LINING', 'FILLING', 'UPPER', 'SOLE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='상품 소재';

-- 상품 세탁 방법
CREATE TABLE product_care (
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  care_group_type varchar(20) NOT NULL COMMENT '세탁 분류 유형',
  care_code varchar(30) NOT NULL COMMENT '표준 세탁 기호 코드',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (product_code, care_group_type),
  KEY ix_product_care_code (care_code, care_group_type),
  CONSTRAINT ck_product_care_care_group_type_in CHECK (care_group_type IN ('WASH', 'BLEACH', 'TUMBLE_DRY', 'NATURAL_DRY', 'IRON', 'DRYCLEAN', 'WETCLEAN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='상품 세탁 방법';

-- 카테고리
CREATE TABLE product_category (
  category_code varchar(30) NOT NULL COMMENT '카테고리 코드',
  parent_code varchar(30) NULL COMMENT '상위 카테고리 코드',
  category_name varchar(50) NOT NULL COMMENT '카테고리 이름',
  depth tinyint NOT NULL COMMENT '단계',
  sort_order smallint NOT NULL DEFAULT 0 COMMENT '정렬 순서',
  item_type varchar(20) NOT NULL COMMENT '품목 유형',
  default_notice_type varchar(20) NOT NULL COMMENT '고시 유형 기본값',
  is_active char(1) NOT NULL DEFAULT 'Y' COMMENT '사용 여부',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (category_code),
  UNIQUE KEY uk_product_category_parent_name (parent_code, category_name),
  CONSTRAINT ck_product_category_item_type_in CHECK (item_type IN ('CLOTHING', 'SHOES', 'BAG', 'ACC')),
  CONSTRAINT ck_product_category_default_notice_type_in CHECK (default_notice_type IN ('CLOTHING', 'SHOES', 'BAG', 'FASHION_ACC', 'JEWELRY_WATCH')),
  CONSTRAINT ck_product_category_is_active_yn CHECK (is_active IN ('Y', 'N'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='카테고리';

-- 표준 색상
CREATE TABLE product_std_color (
  color_code varchar(20) NOT NULL COMMENT '표준 색상 코드',
  color_name varchar(30) NOT NULL COMMENT '색상 이름',
  hex_code char(7) NOT NULL COMMENT '색상값',
  sort_order smallint NOT NULL DEFAULT 0 COMMENT '정렬 순서',
  is_active char(1) NOT NULL DEFAULT 'Y' COMMENT '사용 여부',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (color_code),
  CONSTRAINT ck_product_std_color_is_active_yn CHECK (is_active IN ('Y', 'N'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='표준 색상';

-- 표준 소재
CREATE TABLE product_std_material (
  material_code varchar(30) NOT NULL COMMENT '표준 소재 코드',
  material_name varchar(30) NOT NULL COMMENT '소재 이름',
  sort_order smallint NOT NULL DEFAULT 0 COMMENT '정렬 순서',
  is_active char(1) NOT NULL DEFAULT 'Y' COMMENT '사용 여부',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (material_code),
  UNIQUE KEY uk_product_std_material_name (material_name),
  CONSTRAINT ck_product_std_material_is_active_yn CHECK (is_active IN ('Y', 'N'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='표준 소재';

-- 표준 세탁 기호
CREATE TABLE product_std_care (
  care_code varchar(30) NOT NULL COMMENT '표준 세탁 기호 코드',
  care_group_type varchar(20) NOT NULL COMMENT '세탁 분류 유형',
  care_name varchar(50) NOT NULL COMMENT '세탁 기호 이름',
  icon_url varchar(500) NOT NULL COMMENT '세탁 기호 아이콘 주소',
  sort_order smallint NOT NULL DEFAULT 0 COMMENT '정렬 순서',
  is_active char(1) NOT NULL DEFAULT 'Y' COMMENT '사용 여부',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (care_code),
  UNIQUE KEY uk_product_std_care_name (care_name),
  UNIQUE KEY uk_product_std_care_group (care_code, care_group_type),
  CONSTRAINT ck_product_std_care_care_group_type_in CHECK (care_group_type IN ('WASH', 'BLEACH', 'TUMBLE_DRY', 'NATURAL_DRY', 'IRON', 'DRYCLEAN', 'WETCLEAN')),
  CONSTRAINT ck_product_std_care_is_active_yn CHECK (is_active IN ('Y', 'N'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='표준 세탁 기호';

-- 상품 실측
CREATE TABLE product_size_measure (
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  size_no smallint NOT NULL COMMENT '사이즈 번호',
  measure_item_code varchar(30) NOT NULL COMMENT '실측 항목 코드',
  measure_value decimal(5,1) NOT NULL COMMENT '실측값',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (product_code, size_no, measure_item_code),
  KEY ix_product_size_measure_item (measure_item_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='상품 실측';

-- 실측 항목
CREATE TABLE product_measure_item (
  measure_item_code varchar(30) NOT NULL COMMENT '실측 항목 코드',
  measure_item_name varchar(30) NOT NULL COMMENT '실측 항목 이름',
  item_type varchar(20) NOT NULL COMMENT '품목 유형',
  measure_guide varchar(200) NULL COMMENT '측정 방법',
  sort_order smallint NOT NULL DEFAULT 0 COMMENT '정렬 순서',
  is_active char(1) NOT NULL DEFAULT 'Y' COMMENT '사용 여부',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (measure_item_code),
  UNIQUE KEY uk_product_measure_item_name (measure_item_name),
  CONSTRAINT ck_product_measure_item_item_type_in CHECK (item_type IN ('CLOTHING', 'SHOES', 'BAG', 'ACC')),
  CONSTRAINT ck_product_measure_item_is_active_yn CHECK (is_active IN ('Y', 'N'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='실측 항목';

-- 카테고리 실측 항목
CREATE TABLE product_category_measure_item (
  category_code varchar(30) NOT NULL COMMENT '카테고리 코드',
  measure_item_code varchar(30) NOT NULL COMMENT '실측 항목 코드',
  sort_order smallint NOT NULL DEFAULT 0 COMMENT '정렬 순서',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (category_code, measure_item_code),
  KEY ix_product_category_measure_item (measure_item_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='카테고리 실측 항목';

-- 상품 정보 고시
CREATE TABLE product_notice (
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  notice_type varchar(20) NOT NULL COMMENT '고시 유형',
  item_kind varchar(100) NULL COMMENT '종류',
  material_text varchar(500) NOT NULL COMMENT '소재',
  color_text varchar(200) NULL COMMENT '색상',
  size_text varchar(500) NOT NULL COMMENT '치수',
  weight_text varchar(100) NULL COMMENT '중량',
  manufacturer_name varchar(100) NOT NULL COMMENT '제조자 이름',
  importer_name varchar(100) NULL COMMENT '수입자 이름',
  made_in varchar(100) NOT NULL COMMENT '제조국',
  care_text varchar(1000) NOT NULL COMMENT '취급 시 주의사항',
  manufactured_ym varchar(50) NULL COMMENT '제조연월',
  spec_text varchar(500) NULL COMMENT '주요 사양',
  is_warranty_card char(1) NULL COMMENT '보증서 제공 여부',
  quality_warranty varchar(500) NOT NULL COMMENT '품질보증기준',
  as_manager_name varchar(100) NOT NULL COMMENT 'A/S 책임자 이름',
  as_phone varchar(30) NOT NULL COMMENT 'A/S 전화번호',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (product_code),
  KEY ix_product_notice_type (notice_type),
  CONSTRAINT ck_product_notice_notice_type_in CHECK (notice_type IN ('CLOTHING', 'SHOES', 'BAG', 'FASHION_ACC', 'JEWELRY_WATCH')),
  CONSTRAINT ck_product_notice_item_kind CHECK (notice_type NOT IN ('BAG', 'FASHION_ACC') OR item_kind IS NOT NULL),
  CONSTRAINT ck_product_notice_color_text CHECK (notice_type NOT IN ('CLOTHING', 'SHOES', 'BAG') OR color_text IS NOT NULL),
  CONSTRAINT ck_product_notice_manufactured_ym CHECK (notice_type <> 'CLOTHING' OR manufactured_ym IS NOT NULL),
  CONSTRAINT ck_product_notice_is_warranty_card_yn CHECK (is_warranty_card IN ('Y', 'N')),
  CONSTRAINT ck_product_notice_is_warranty_card CHECK (notice_type <> 'JEWELRY_WATCH' OR (weight_text IS NOT NULL AND spec_text IS NOT NULL AND is_warranty_card IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='상품 정보 고시';

-- 옵션 재고
CREATE TABLE product_option_stock (
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  option_no smallint NOT NULL COMMENT '옵션 번호',
  stock_qty int NOT NULL DEFAULT 0 COMMENT '재고 수량',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (product_code, option_no),
  CONSTRAINT ck_product_option_stock_stock_qty CHECK (stock_qty >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='옵션 재고';

-- 상품 재고 이력
CREATE TABLE product_stock_history (
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  option_no smallint NOT NULL COMMENT '옵션 번호',
  history_no int NOT NULL COMMENT '이력 번호',
  change_type varchar(20) NOT NULL COMMENT '변경 유형',
  change_qty int NOT NULL COMMENT '변경 수량',
  after_stock_qty int NOT NULL COMMENT '변경 후 재고 수량',
  order_no varchar(20) NULL COMMENT '주문 번호',
  item_no smallint NULL COMMENT '주문 상세 번호',
  claim_no smallint NULL COMMENT '반품·교환 신청 번호',
  cancel_payment_no smallint NULL COMMENT '취소 결제 번호',
  actor_type varchar(20) NOT NULL COMMENT '처리 주체 유형',
  reason varchar(200) NULL COMMENT '변경 사유',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (product_code, option_no, history_no),
  KEY ix_product_stock_history_order_item (order_no, item_no),
  KEY ix_product_stock_history_claim_item (order_no, claim_no, item_no),
  KEY ix_product_stock_history_cancel_item (order_no, cancel_payment_no, item_no),
  KEY ix_product_stock_history_type (change_type, created_at),
  CONSTRAINT ck_product_stock_history_change_type_in CHECK (change_type IN ('INBOUND', 'ADJUST', 'ORDER', 'ORDER_RESTORE', 'CLAIM_RESTOCK', 'EXCHANGE')),
  CONSTRAINT ck_product_stock_history_change_qty CHECK (change_qty <> 0),
  CONSTRAINT ck_product_stock_history_after_stock_qty CHECK (after_stock_qty >= 0),
  CONSTRAINT ck_product_stock_history_item_no CHECK ((change_type IN ('INBOUND', 'ADJUST') AND order_no IS NULL AND item_no IS NULL AND claim_no IS NULL AND cancel_payment_no IS NULL) OR (change_type NOT IN ('INBOUND', 'ADJUST') AND order_no IS NOT NULL AND item_no IS NOT NULL)),
  CONSTRAINT ck_product_stock_history_claim_no CHECK ((change_type IN ('CLAIM_RESTOCK', 'EXCHANGE')) = (claim_no IS NOT NULL)),
  CONSTRAINT ck_product_stock_history_cancel_payment_no CHECK (cancel_payment_no IS NULL OR change_type = 'ORDER_RESTORE'),
  CONSTRAINT ck_product_stock_history_actor_type_in CHECK (actor_type IN ('CUSTOMER', 'BRAND', 'ADMIN', 'SYSTEM'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='상품 재고 이력';

-- 상품 찜
CREATE TABLE product_like (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  liked_price bigint NOT NULL COMMENT '찜 당시 판매가',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id, product_code),
  KEY ix_product_like_member (member_id, created_at),
  KEY ix_product_like_product (product_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='상품 찜';

-- 재입고 알림 신청
CREATE TABLE product_restock_alert (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  option_no smallint NOT NULL COMMENT '옵션 번호',
  notified_at datetime NULL COMMENT '알림 발송일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id, product_code, option_no),
  KEY ix_product_restock_alert_option (product_code, option_no, notified_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='재입고 알림 신청';

-- 검색 기록
CREATE TABLE search_log (
  visitor_key char(36) NOT NULL COMMENT '방문자 키',
  search_no int NOT NULL COMMENT '검색 번호',
  member_id varchar(20) NULL COMMENT '회원 아이디',
  keyword varchar(100) NOT NULL COMMENT '검색어',
  result_count int NOT NULL COMMENT '검색 결과 수',
  search_input_type varchar(20) NOT NULL DEFAULT 'TYPED' COMMENT '검색 입력 유형',
  search_channel varchar(20) NOT NULL COMMENT '검색 경로',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (visitor_key, search_no),
  KEY ix_search_log_created (created_at),
  KEY ix_search_log_member (member_id, created_at),
  CONSTRAINT ck_search_log_result_count CHECK (result_count >= 0),
  CONSTRAINT ck_search_log_search_input_type_in CHECK (search_input_type IN ('TYPED', 'RELATED', 'POPULAR')),
  CONSTRAINT ck_search_log_search_channel_in CHECK (search_channel IN ('PC_WEB', 'MOBILE_WEB', 'APP_IOS', 'APP_ANDROID'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='검색 기록';

-- 연관 검색어
CREATE TABLE search_related_keyword (
  keyword varchar(100) NOT NULL COMMENT '검색어',
  related_keyword varchar(100) NOT NULL COMMENT '연관 검색어',
  co_search_count int NOT NULL DEFAULT 0 COMMENT '함께 검색 수',
  is_pinned char(1) NOT NULL DEFAULT 'N' COMMENT '운영자 지정 여부',
  is_active char(1) NOT NULL DEFAULT 'Y' COMMENT '사용 여부',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (keyword, related_keyword),
  CONSTRAINT ck_search_related_keyword_related_keyword CHECK (related_keyword <> keyword),
  CONSTRAINT ck_search_related_keyword_co_search_count CHECK (co_search_count >= 0),
  CONSTRAINT ck_search_related_keyword_is_pinned_yn CHECK (is_pinned IN ('Y', 'N')),
  CONSTRAINT ck_search_related_keyword_is_active_yn CHECK (is_active IN ('Y', 'N'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='연관 검색어';

-- 장바구니 상품
CREATE TABLE cart_item (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  option_no smallint NOT NULL COMMENT '옵션 번호',
  quantity smallint NOT NULL DEFAULT 1 COMMENT '수량',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id, product_code, option_no),
  KEY ix_cart_item_option (product_code, option_no),
  CONSTRAINT ck_cart_item_quantity CHECK (quantity >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='장바구니 상품';

-- 주문
CREATE TABLE orders (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  order_sheet_key char(36) NOT NULL COMMENT '주문서 키',
  member_id varchar(20) NULL COMMENT '회원 아이디',
  guest_password_hash varchar(255) NULL COMMENT '비회원 주문 비밀번호(해시)',
  order_type varchar(20) NOT NULL DEFAULT 'NORMAL' COMMENT '주문 유형',
  order_channel varchar(20) NOT NULL COMMENT '주문 경로',
  orderer_name varchar(50) NOT NULL COMMENT '주문자 이름',
  orderer_phone_enc varchar(255) NOT NULL COMMENT '주문자 휴대폰 번호(암호화)',
  orderer_phone_hash char(64) NOT NULL COMMENT '주문자 휴대폰 번호 검색값',
  orderer_email varchar(100) NOT NULL COMMENT '주문자 이메일',
  orderer_verified_at datetime NULL COMMENT '주문자 인증일시',
  product_amount bigint NOT NULL COMMENT '상품 금액',
  discount_amount bigint NOT NULL DEFAULT 0 COMMENT '할인 금액',
  point_amount bigint NOT NULL DEFAULT 0 COMMENT '포인트 사용 금액',
  shipping_fee bigint NOT NULL DEFAULT 0 COMMENT '배송비',
  pay_amount bigint NOT NULL COMMENT '결제 금액',
  status varchar(20) NOT NULL DEFAULT 'PAYMENT_WAITING' COMMENT '상태',
  paid_at datetime NULL COMMENT '결제일시',
  cancelled_at datetime NULL COMMENT '취소일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no),
  UNIQUE KEY uk_orders_sheet_key (order_sheet_key),
  KEY ix_orders_member (member_id, created_at),
  KEY ix_orders_status (status, created_at),
  KEY ix_orders_orderer_phone (orderer_phone_hash),
  CONSTRAINT ck_orders_member_id CHECK (member_id IS NOT NULL OR guest_password_hash IS NOT NULL),
  CONSTRAINT ck_orders_order_type_in CHECK (order_type IN ('NORMAL', 'GIFT')),
  CONSTRAINT ck_orders_order_channel_in CHECK (order_channel IN ('PC_WEB', 'MOBILE_WEB', 'APP_IOS', 'APP_ANDROID')),
  CONSTRAINT ck_orders_point_amount CHECK (point_amount = 0 OR member_id IS NOT NULL),
  CONSTRAINT ck_orders_pay_amount CHECK (pay_amount = product_amount - discount_amount - point_amount + shipping_fee),
  CONSTRAINT ck_orders_status_in CHECK (status IN ('PAYMENT_WAITING', 'PAID', 'CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='주문';

-- 주문 브랜드
CREATE TABLE order_brand (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  brand_id varchar(30) NOT NULL COMMENT '브랜드 아이디',
  brand_name_en varchar(100) NOT NULL COMMENT '브랜드 영문명',
  product_amount bigint NOT NULL COMMENT '상품 금액',
  shipping_fee bigint NOT NULL DEFAULT 0 COMMENT '배송비',
  extra_shipping_fee bigint NOT NULL DEFAULT 0 COMMENT '지역 추가 배송비',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, brand_id),
  KEY ix_order_brand_brand (brand_id, created_at),
  CONSTRAINT ck_order_brand_extra_shipping_fee CHECK (extra_shipping_fee <= shipping_fee)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='주문 브랜드';

-- 주문 상세
CREATE TABLE order_item (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  item_no smallint NOT NULL COMMENT '주문 상세 번호',
  brand_id varchar(30) NOT NULL COMMENT '브랜드 아이디',
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  option_no smallint NOT NULL COMMENT '옵션 번호',
  product_name varchar(200) NOT NULL COMMENT '상품 이름',
  brand_color_name varchar(50) NOT NULL COMMENT '브랜드 색상 이름',
  size_label varchar(20) NOT NULL COMMENT '사이즈',
  list_price bigint NOT NULL COMMENT '정가',
  sale_price bigint NOT NULL COMMENT '판매가',
  extra_price bigint NOT NULL DEFAULT 0 COMMENT '추가 금액',
  quantity smallint NOT NULL COMMENT '수량',
  discount_amount bigint NOT NULL DEFAULT 0 COMMENT '할인 금액',
  point_amount bigint NOT NULL DEFAULT 0 COMMENT '포인트 사용 금액',
  earn_point int NOT NULL DEFAULT 0 COMMENT '적립 예정 포인트',
  commission_rate decimal(5,2) NOT NULL COMMENT '수수료율',
  status varchar(20) NOT NULL DEFAULT 'ORDERED' COMMENT '상태',
  confirmed_at datetime NULL COMMENT '구매확정일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, item_no),
  KEY ix_order_item_brand (order_no, brand_id),
  UNIQUE KEY uk_order_item_brand (order_no, item_no, brand_id),
  KEY ix_order_item_option (product_code, option_no),
  CONSTRAINT ck_order_item_sale_price CHECK (sale_price <= list_price),
  CONSTRAINT ck_order_item_quantity CHECK (quantity >= 1),
  CONSTRAINT ck_order_item_commission_rate CHECK (commission_rate BETWEEN 0 AND 100),
  CONSTRAINT ck_order_item_status_in CHECK (status IN ('ORDERED', 'PREPARING', 'SHIPPING', 'DELIVERED', 'CONFIRMED', 'CANCELLED', 'RETURNED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='주문 상세';

-- 주문 배송지
CREATE TABLE order_delivery (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  recipient_name varchar(50) NOT NULL COMMENT '배송지 받는 분 이름',
  recipient_phone_enc varchar(255) NOT NULL COMMENT '배송지 받는 분 연락처(암호화)',
  zipcode char(5) NOT NULL COMMENT '배송지 우편번호',
  address1 varchar(200) NOT NULL COMMENT '배송지 기본 주소',
  address2 varchar(200) NULL COMMENT '배송지 상세 주소',
  delivery_request varchar(100) NULL COMMENT '배송지 배송 요청사항',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='주문 배송지';

-- 주문 배송지 변경 이력
CREATE TABLE order_delivery_history (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  history_no smallint NOT NULL COMMENT '이력 번호',
  recipient_name varchar(50) NOT NULL COMMENT '배송지 받는 분 이름',
  recipient_phone_enc varchar(255) NOT NULL COMMENT '배송지 받는 분 연락처(암호화)',
  zipcode char(5) NOT NULL COMMENT '배송지 우편번호',
  address1 varchar(200) NOT NULL COMMENT '배송지 기본 주소',
  address2 varchar(200) NULL COMMENT '배송지 상세 주소',
  delivery_request varchar(100) NULL COMMENT '배송지 배송 요청사항',
  actor_type varchar(20) NOT NULL COMMENT '처리 주체 유형',
  reason varchar(200) NULL COMMENT '변경 사유',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, history_no),
  CONSTRAINT ck_order_delivery_history_actor_type_in CHECK (actor_type IN ('CUSTOMER', 'BRAND', 'ADMIN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='주문 배송지 변경 이력';

-- 주문 상세 상태 이력
CREATE TABLE order_item_history (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  item_no smallint NOT NULL COMMENT '주문 상세 번호',
  history_no smallint NOT NULL COMMENT '이력 번호',
  prev_status varchar(20) NULL COMMENT '이전 상태',
  status varchar(20) NOT NULL COMMENT '상태',
  actor_type varchar(20) NOT NULL COMMENT '처리 주체 유형',
  reason varchar(200) NULL COMMENT '변경 사유',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, item_no, history_no),
  KEY ix_order_item_history_status (status, created_at),
  CONSTRAINT ck_order_item_history_prev_status_in CHECK (prev_status IN ('ORDERED', 'PREPARING', 'SHIPPING', 'DELIVERED', 'CONFIRMED', 'CANCELLED', 'RETURNED')),
  CONSTRAINT ck_order_item_history_status_in CHECK (status IN ('ORDERED', 'PREPARING', 'SHIPPING', 'DELIVERED', 'CONFIRMED', 'CANCELLED', 'RETURNED')),
  CONSTRAINT ck_order_item_history_actor_type_in CHECK (actor_type IN ('CUSTOMER', 'BRAND', 'ADMIN', 'SYSTEM'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='주문 상세 상태 이력';

-- 주문 번호 채번
CREATE TABLE order_no_counter (
  counter_date date NOT NULL COMMENT '채번 일자',
  last_no int NOT NULL COMMENT '마지막 번호',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (counter_date),
  CONSTRAINT ck_order_no_counter_last_no CHECK (last_no BETWEEN 1 AND 999999)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='주문 번호 채번';

-- 주문 약관 동의
CREATE TABLE order_terms_agreement (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  terms_type varchar(30) NOT NULL COMMENT '약관 유형',
  version smallint NOT NULL COMMENT '약관 버전',
  ip_address varchar(45) NOT NULL COMMENT '접속 IP',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, terms_type),
  KEY ix_order_terms_agreement_terms (terms_type, version),
  CONSTRAINT ck_order_terms_agreement_terms_type_in CHECK (terms_type IN ('SERVICE', 'PRIVACY', 'AGE_14', 'MARKETING', 'SIZE_RECOMMEND', 'ORDER_PURCHASE', 'ORDER_SELLER_PRIVACY', 'ORDER_GUEST_PRIVACY'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='주문 약관 동의';

-- 주문 취소 신청
CREATE TABLE order_cancel_request (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  cancel_request_no smallint NOT NULL COMMENT '취소 신청 번호',
  brand_id varchar(30) NOT NULL COMMENT '브랜드 아이디',
  requester_type varchar(20) NOT NULL COMMENT '신청 주체 유형',
  cancel_reason_type varchar(20) NOT NULL COMMENT '취소 사유 유형',
  cancel_reason varchar(200) NULL COMMENT '취소 사유',
  is_approval_required char(1) NOT NULL COMMENT '브랜드 승인 필요 여부',
  status varchar(20) NOT NULL DEFAULT 'REQUESTED' COMMENT '상태',
  reject_reason varchar(200) NULL COMMENT '거부 사유',
  closed_at datetime NULL COMMENT '종료일시',
  bank_code char(3) NULL COMMENT '은행 코드',
  account_no_enc varchar(255) NULL COMMENT '환불 계좌번호(암호화)',
  account_holder varchar(50) NULL COMMENT '환불 계좌 예금주',
  holder_verified_at datetime NULL COMMENT '환불 계좌 예금주 확인일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, cancel_request_no),
  KEY ix_order_cancel_request_order_brand (order_no, brand_id),
  UNIQUE KEY uk_order_cancel_request_brand (order_no, cancel_request_no, brand_id),
  KEY ix_order_cancel_request_brand (brand_id, status, created_at),
  CONSTRAINT ck_order_cancel_request_requester_type_in CHECK (requester_type IN ('CUSTOMER', 'BRAND', 'ADMIN')),
  CONSTRAINT ck_order_cancel_request_cancel_reason_type_in CHECK (cancel_reason_type IN ('CHANGE_MIND', 'OUT_OF_STOCK', 'DELAY', 'ADMIN', 'ETC')),
  CONSTRAINT ck_order_cancel_request_cancel_reason_type CHECK (cancel_reason_type <> 'RETURN'),
  CONSTRAINT ck_order_cancel_request_is_approval_required_yn CHECK (is_approval_required IN ('Y', 'N')),
  CONSTRAINT ck_order_cancel_request_is_approval_required CHECK (is_approval_required = 'Y' OR status = 'COMPLETED'),
  CONSTRAINT ck_order_cancel_request_status_in CHECK (status IN ('REQUESTED', 'COMPLETED', 'REJECTED', 'WITHDRAWN')),
  CONSTRAINT ck_order_cancel_request_reject_reason CHECK ((status = 'REJECTED') = (reject_reason IS NOT NULL)),
  CONSTRAINT ck_order_cancel_request_closed_at CHECK ((status = 'REQUESTED') = (closed_at IS NULL)),
  CONSTRAINT ck_order_cancel_request_bank_code CHECK ((bank_code IS NULL) = (account_no_enc IS NULL) AND (account_holder IS NULL) = (account_no_enc IS NULL)),
  CONSTRAINT ck_order_cancel_request_account_no_enc CHECK (closed_at IS NULL OR account_no_enc IS NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='주문 취소 신청';

-- 주문 취소 신청 상세
CREATE TABLE order_cancel_request_item (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  cancel_request_no smallint NOT NULL COMMENT '취소 신청 번호',
  item_no smallint NOT NULL COMMENT '주문 상세 번호',
  brand_id varchar(30) NOT NULL COMMENT '브랜드 아이디',
  quantity smallint NOT NULL COMMENT '수량',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, cancel_request_no, item_no),
  KEY ix_order_cancel_request_item_request (order_no, cancel_request_no, brand_id),
  KEY ix_order_cancel_request_item_order_item (order_no, item_no, brand_id),
  CONSTRAINT ck_order_cancel_request_item_quantity CHECK (quantity >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='주문 취소 신청 상세';

-- 주문 취소 처리 이력
CREATE TABLE order_cancel_request_history (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  cancel_request_no smallint NOT NULL COMMENT '취소 신청 번호',
  history_no smallint NOT NULL COMMENT '이력 번호',
  action_type varchar(20) NOT NULL COMMENT '처리 유형',
  prev_status varchar(20) NULL COMMENT '이전 상태',
  status varchar(20) NOT NULL COMMENT '상태',
  actor_type varchar(20) NOT NULL COMMENT '처리 주체 유형',
  reason varchar(200) NULL COMMENT '변경 사유',
  cancel_payment_no smallint NULL COMMENT '취소 결제 번호',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, cancel_request_no, history_no),
  KEY ix_order_cancel_request_history_cancel (order_no, cancel_payment_no),
  KEY ix_order_cancel_request_history_action (action_type, created_at),
  CONSTRAINT ck_order_cancel_request_history_action_type_in CHECK (action_type IN ('REQUEST', 'COMPLETE', 'REJECT', 'WITHDRAW', 'REFUND_COMPLETE', 'REFUND_FAIL', 'STOCK_RESTORE')),
  CONSTRAINT ck_order_cancel_request_history_prev_status_in CHECK (prev_status IN ('REQUESTED', 'COMPLETED', 'REJECTED', 'WITHDRAWN')),
  CONSTRAINT ck_order_cancel_request_history_status_in CHECK (status IN ('REQUESTED', 'COMPLETED', 'REJECTED', 'WITHDRAWN')),
  CONSTRAINT ck_order_cancel_request_history_actor_type_in CHECK (actor_type IN ('CUSTOMER', 'BRAND', 'ADMIN', 'SYSTEM')),
  CONSTRAINT ck_order_cancel_request_history_reason CHECK (action_type NOT IN ('REJECT', 'REFUND_FAIL') OR reason IS NOT NULL),
  CONSTRAINT ck_order_cancel_request_history_cancel_payment_no CHECK ((action_type IN ('REFUND_COMPLETE', 'REFUND_FAIL', 'STOCK_RESTORE')) = (cancel_payment_no IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='주문 취소 처리 이력';

-- 결제
CREATE TABLE payment (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  payment_no smallint NOT NULL COMMENT '결제 번호',
  tx_type varchar(20) NOT NULL DEFAULT 'PAY' COMMENT '거래 유형',
  payment_type varchar(20) NOT NULL DEFAULT 'ORDER' COMMENT '결제 유형',
  claim_no smallint NULL COMMENT '반품·교환 신청 번호',
  cancel_request_no smallint NULL COMMENT '취소 신청 번호',
  orig_payment_no smallint NULL COMMENT '원결제 번호',
  pay_method varchar(20) NOT NULL COMMENT '결제 수단',
  easy_pay_provider varchar(20) NULL COMMENT '간편결제 종류',
  pg_provider varchar(20) NOT NULL COMMENT 'PG사',
  pg_tx_id varchar(100) NULL COMMENT 'PG 거래 번호',
  amount bigint NOT NULL COMMENT '거래 금액',
  cancelled_amount bigint NOT NULL DEFAULT 0 COMMENT '누적 취소 금액',
  status varchar(20) NOT NULL DEFAULT 'WAITING' COMMENT '상태',
  fail_reason varchar(200) NULL COMMENT '실패 사유',
  cancel_reason_type varchar(20) NULL COMMENT '취소 사유 유형',
  cancel_reason varchar(200) NULL COMMENT '취소 사유',
  refund_method varchar(20) NULL COMMENT '환불 방법',
  bank_code char(3) NULL COMMENT '은행 코드',
  account_no_enc varchar(255) NULL COMMENT '환불 계좌번호(암호화)',
  account_holder varchar(50) NULL COMMENT '환불 계좌 예금주',
  holder_verified_at datetime NULL COMMENT '환불 계좌 예금주 확인일시',
  completed_at datetime NULL COMMENT '완료일시',
  failed_at datetime NULL COMMENT '실패일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, payment_no),
  UNIQUE KEY uk_payment_pg_tx (pg_provider, pg_tx_id),
  UNIQUE KEY ux_payment_success ((CASE WHEN tx_type = 'PAY' AND payment_type = 'ORDER' AND status = 'COMPLETED' THEN order_no END)),
  KEY ix_payment_orig (order_no, orig_payment_no),
  KEY ix_payment_claim (order_no, claim_no),
  KEY ix_payment_cancel_request (order_no, cancel_request_no),
  KEY ix_payment_cancel_reason (cancel_reason_type, created_at),
  CONSTRAINT ck_payment_tx_type_in CHECK (tx_type IN ('PAY', 'CANCEL')),
  CONSTRAINT ck_payment_tx_type CHECK ((tx_type = 'CANCEL') = (orig_payment_no IS NOT NULL)),
  CONSTRAINT ck_payment_payment_type_in CHECK (payment_type IN ('ORDER', 'CLAIM_FEE')),
  CONSTRAINT ck_payment_claim_no CHECK (tx_type = 'CANCEL' OR (payment_type = 'CLAIM_FEE') = (claim_no IS NOT NULL)),
  CONSTRAINT ck_payment_cancel_request_no CHECK (tx_type = 'PAY' OR (cancel_request_no IS NULL) <> (claim_no IS NULL)),
  CONSTRAINT ck_payment_pay_method_in CHECK (pay_method IN ('CARD', 'EASY_PAY', 'VIRTUAL_ACCOUNT', 'BANK_TRANSFER', 'MOBILE')),
  CONSTRAINT ck_payment_easy_pay_provider_in CHECK (easy_pay_provider IN ('NAVERPAY', 'SSGPAY', 'SMILEPAY', 'KAKAOPAY', 'TOSSPAY', 'SAMSUNGPAY', 'PAYCO')),
  CONSTRAINT ck_payment_easy_pay_provider CHECK ((pay_method = 'EASY_PAY') = (easy_pay_provider IS NOT NULL)),
  CONSTRAINT ck_payment_pg_provider_in CHECK (pg_provider IN ('TOSS', 'INICIS', 'KCP', 'NICE')),
  CONSTRAINT ck_payment_amount CHECK ((tx_type = 'PAY' AND amount > 0) OR (tx_type = 'CANCEL' AND amount <= 0)),
  CONSTRAINT ck_payment_cancelled_amount CHECK (cancelled_amount >= 0 AND (tx_type = 'PAY' OR cancelled_amount = 0) AND (tx_type = 'CANCEL' OR cancelled_amount <= amount)),
  CONSTRAINT ck_payment_status_in CHECK (status IN ('WAITING', 'COMPLETED', 'FAILED')),
  CONSTRAINT ck_payment_cancel_reason_type_in CHECK (cancel_reason_type IN ('CHANGE_MIND', 'OUT_OF_STOCK', 'DELAY', 'RETURN', 'ADMIN', 'ETC')),
  CONSTRAINT ck_payment_cancel_reason_type CHECK ((tx_type = 'CANCEL') = (cancel_reason_type IS NOT NULL AND refund_method IS NOT NULL)),
  CONSTRAINT ck_payment_cancel_reason_type_2 CHECK (tx_type = 'PAY' OR payment_type = 'CLAIM_FEE' OR (cancel_reason_type = 'RETURN') = (claim_no IS NOT NULL)),
  CONSTRAINT ck_payment_refund_method_in CHECK (refund_method IN ('PG_CANCEL', 'ACCOUNT_TRANSFER')),
  CONSTRAINT ck_payment_bank_code CHECK (tx_type = 'PAY' OR (refund_method = 'ACCOUNT_TRANSFER') = (bank_code IS NOT NULL AND account_no_enc IS NOT NULL AND account_holder IS NOT NULL)),
  CONSTRAINT ck_payment_t CHECK (tx_type = 'CANCEL' OR (cancel_request_no IS NULL AND cancel_reason IS NULL AND account_no_enc IS NULL AND account_holder IS NULL AND holder_verified_at IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='결제';

-- 결제 카드 정보
CREATE TABLE payment_card (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  payment_no smallint NOT NULL COMMENT '결제 번호',
  card_company_code varchar(10) NOT NULL COMMENT '카드사 코드',
  card_no_masked varchar(30) NULL COMMENT '카드 번호(마스킹)',
  installment_months tinyint NOT NULL DEFAULT 0 COMMENT '할부 개월 수',
  approval_no varchar(20) NOT NULL COMMENT '카드 승인번호',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, payment_no),
  KEY ix_payment_card_approval (approval_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='결제 카드 정보';

-- 결제 가상계좌 정보
CREATE TABLE payment_vaccount (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  payment_no smallint NOT NULL COMMENT '결제 번호',
  bank_code char(3) NOT NULL COMMENT '은행 코드',
  vaccount_no varchar(30) NOT NULL COMMENT '가상계좌 번호',
  deposit_due_at datetime NOT NULL COMMENT '입금 기한',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, payment_no),
  KEY ix_payment_vaccount_due (deposit_due_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='결제 가상계좌 정보';

-- 결제 취소 상세
CREATE TABLE payment_cancel_item (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  payment_no smallint NOT NULL COMMENT '결제 번호',
  item_no smallint NOT NULL COMMENT '주문 상세 번호',
  quantity smallint NOT NULL COMMENT '수량',
  cancel_amount bigint NOT NULL COMMENT '취소 금액',
  point_refund_amount bigint NOT NULL DEFAULT 0 COMMENT '포인트 환원 금액',
  shipping_refund_amount bigint NOT NULL DEFAULT 0 COMMENT '배송비 환불 금액',
  shipping_deduct_amount bigint NOT NULL DEFAULT 0 COMMENT '배송비 차감 금액',
  coupon_deduct_amount bigint NOT NULL DEFAULT 0 COMMENT '쿠폰 차감 금액',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, payment_no, item_no),
  KEY ix_payment_cancel_item_order_item (order_no, item_no),
  CONSTRAINT ck_payment_cancel_item_quantity CHECK (quantity >= 1),
  CONSTRAINT ck_payment_cancel_item_coupon_deduct_amount CHECK (coupon_deduct_amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='결제 취소 상세';

-- 현금영수증
CREATE TABLE payment_cash_receipt (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  receipt_no smallint NOT NULL COMMENT '현금영수증 번호',
  payment_no smallint NOT NULL COMMENT '결제 번호',
  cancel_payment_no smallint NULL COMMENT '취소 결제 번호',
  issue_type varchar(20) NOT NULL COMMENT '발급 유형',
  usage_type varchar(20) NOT NULL COMMENT '용도 유형',
  id_no_type varchar(20) NOT NULL COMMENT '발급 번호 유형',
  id_no_enc varchar(255) NULL COMMENT '발급 번호(암호화)',
  receipt_amount bigint NOT NULL COMMENT '발급 금액',
  supply_amount bigint NOT NULL COMMENT '공급가액',
  vat_amount bigint NOT NULL COMMENT '부가세',
  status varchar(20) NOT NULL DEFAULT 'REQUESTED' COMMENT '상태',
  receipt_fail_reason varchar(200) NULL COMMENT '발급 실패 사유',
  pg_receipt_key varchar(100) NULL COMMENT 'PG 현금영수증 키',
  nts_approval_no varchar(20) NULL COMMENT '국세청 승인번호',
  receipt_url varchar(500) NULL COMMENT '현금영수증 조회 주소',
  issued_at datetime NULL COMMENT '발급일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, receipt_no),
  KEY ix_payment_cash_receipt_payment (order_no, payment_no),
  KEY ix_payment_cash_receipt_cancel (order_no, cancel_payment_no),
  UNIQUE KEY uk_payment_cash_receipt_key (pg_receipt_key),
  KEY ix_payment_cash_receipt_status (status, created_at),
  CONSTRAINT ck_payment_cash_receipt_cancel_payment_no CHECK ((issue_type = 'CANCEL') = (cancel_payment_no IS NOT NULL)),
  CONSTRAINT ck_payment_cash_receipt_issue_type_in CHECK (issue_type IN ('ISSUE', 'CANCEL')),
  CONSTRAINT ck_payment_cash_receipt_usage_type_in CHECK (usage_type IN ('INCOME_DEDUCTION', 'EXPENSE_PROOF')),
  CONSTRAINT ck_payment_cash_receipt_id_no_type_in CHECK (id_no_type IN ('PHONE', 'BIZ_NO', 'CARD', 'SELF')),
  CONSTRAINT ck_payment_cash_receipt_id_no_enc CHECK ((id_no_type = 'SELF') = (id_no_enc IS NULL)),
  CONSTRAINT ck_payment_cash_receipt_receipt_amount CHECK (receipt_amount = supply_amount + vat_amount),
  CONSTRAINT ck_payment_cash_receipt_status_in CHECK (status IN ('REQUESTED', 'ISSUED', 'FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='현금영수증';

-- 출고
CREATE TABLE delivery_shipment (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  shipment_no smallint NOT NULL COMMENT '출고 번호',
  brand_id varchar(30) NOT NULL COMMENT '브랜드 아이디',
  claim_no smallint NULL COMMENT '반품·교환 신청 번호',
  status varchar(20) NOT NULL DEFAULT 'READY' COMMENT '상태',
  carrier_code varchar(20) NULL COMMENT '택배사 코드',
  invoice_no varchar(30) NULL COMMENT '송장 번호',
  planned_ship_date date NULL COMMENT '발송 예정일',
  invoiced_at datetime NULL COMMENT '송장 입력일시',
  shipped_at datetime NULL COMMENT '배송 시작일시',
  delivered_at datetime NULL COMMENT '배송 완료일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, shipment_no),
  KEY ix_delivery_shipment_order_brand (order_no, brand_id),
  KEY ix_delivery_shipment_claim (order_no, claim_no),
  UNIQUE KEY uk_delivery_shipment_brand (order_no, shipment_no, brand_id),
  KEY ix_delivery_shipment_invoice (carrier_code, invoice_no, created_at),
  KEY ix_delivery_shipment_brand (brand_id, status, created_at),
  KEY ix_delivery_shipment_delivered (status, delivered_at),
  CONSTRAINT ck_delivery_shipment_status_in CHECK (status IN ('READY', 'INVOICED', 'SHIPPING', 'DELIVERED')),
  CONSTRAINT ck_delivery_shipment_status CHECK (status = 'READY' OR (carrier_code IS NOT NULL AND invoice_no IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='출고';

-- 출고 상세
CREATE TABLE delivery_shipment_item (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  item_no smallint NOT NULL COMMENT '주문 상세 번호',
  shipment_no smallint NOT NULL COMMENT '출고 번호',
  brand_id varchar(30) NOT NULL COMMENT '브랜드 아이디',
  quantity smallint NOT NULL COMMENT '수량',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, item_no, shipment_no),
  KEY ix_delivery_shipment_item_order_item (order_no, item_no, brand_id),
  KEY ix_delivery_shipment_item_shipment (order_no, shipment_no, brand_id),
  CONSTRAINT ck_delivery_shipment_item_quantity CHECK (quantity >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='출고 상세';

-- 배송 추적 이력
CREATE TABLE delivery_tracking (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  shipment_no smallint NOT NULL COMMENT '출고 번호',
  tracking_no smallint NOT NULL COMMENT '추적 번호',
  event_type varchar(20) NOT NULL COMMENT '추적 이벤트 유형',
  event_location varchar(100) NULL COMMENT '처리 위치',
  event_message varchar(200) NULL COMMENT '택배사 메시지',
  event_at datetime NOT NULL COMMENT '이벤트 일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, shipment_no, tracking_no),
  UNIQUE KEY uk_delivery_tracking_event (order_no, shipment_no, event_type, event_at),
  CONSTRAINT ck_delivery_tracking_event_type_in CHECK (event_type IN ('PICKED_UP', 'IN_TRANSIT', 'OUT_FOR_DELIVERY', 'DELIVERED', 'FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='배송 추적 이력';

-- 택배사
CREATE TABLE delivery_carrier (
  carrier_code varchar(20) NOT NULL COMMENT '택배사 코드',
  carrier_name varchar(50) NOT NULL COMMENT '택배사 이름',
  tracking_url varchar(300) NULL COMMENT '송장 조회 주소',
  sort_order smallint NOT NULL DEFAULT 0 COMMENT '정렬 순서',
  is_active char(1) NOT NULL DEFAULT 'Y' COMMENT '사용 여부',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (carrier_code),
  UNIQUE KEY uk_delivery_carrier_name (carrier_name),
  CONSTRAINT ck_delivery_carrier_is_active_yn CHECK (is_active IN ('Y', 'N'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='택배사';

-- 반품·교환 신청
CREATE TABLE delivery_claim (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  claim_no smallint NOT NULL COMMENT '반품·교환 신청 번호',
  brand_id varchar(30) NOT NULL COMMENT '브랜드 아이디',
  claim_type varchar(20) NOT NULL COMMENT '신청 유형',
  claim_reason_type varchar(20) NOT NULL COMMENT '신청 사유 유형',
  claim_reason varchar(500) NULL COMMENT '신청 사유',
  fault_type varchar(20) NOT NULL COMMENT '귀책 유형',
  claim_shipping_fee bigint NOT NULL DEFAULT 0 COMMENT '반품·교환 배송비',
  fee_pay_method varchar(20) NOT NULL COMMENT '배송비 결제 방식',
  status varchar(20) NOT NULL DEFAULT 'REQUESTED' COMMENT '상태',
  reject_reason varchar(200) NULL COMMENT '거부 사유',
  approved_at datetime NULL COMMENT '승인일시',
  collected_at datetime NULL COMMENT '회수 완료일시',
  closed_at datetime NULL COMMENT '종료일시',
  bank_code char(3) NULL COMMENT '은행 코드',
  account_no_enc varchar(255) NULL COMMENT '환불 계좌번호(암호화)',
  account_holder varchar(50) NULL COMMENT '환불 계좌 예금주',
  holder_verified_at datetime NULL COMMENT '환불 계좌 예금주 확인일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, claim_no),
  KEY ix_delivery_claim_order_brand (order_no, brand_id),
  UNIQUE KEY uk_delivery_claim_brand (order_no, claim_no, brand_id),
  KEY ix_delivery_claim_brand (brand_id, claim_type, status, created_at),
  KEY ix_delivery_claim_reason (claim_reason_type, created_at),
  CONSTRAINT ck_delivery_claim_claim_type_in CHECK (claim_type IN ('RETURN', 'EXCHANGE')),
  CONSTRAINT ck_delivery_claim_claim_reason_type_in CHECK (claim_reason_type IN ('CHANGE_MIND', 'SIZE', 'COLOR', 'DEFECT', 'DAMAGED', 'WRONG_ITEM', 'DELAY', 'ETC')),
  CONSTRAINT ck_delivery_claim_fault_type_in CHECK (fault_type IN ('CUSTOMER', 'SELLER')),
  CONSTRAINT ck_delivery_claim_claim_shipping_fee CHECK (claim_shipping_fee >= 0),
  CONSTRAINT ck_delivery_claim_fee_pay_method_in CHECK (fee_pay_method IN ('REFUND_DEDUCT', 'PAYMENT', 'NONE')),
  CONSTRAINT ck_delivery_claim_fee_pay_method CHECK ((claim_shipping_fee = 0) = (fee_pay_method = 'NONE')),
  CONSTRAINT ck_delivery_claim_status_in CHECK (status IN ('REQUESTED', 'COLLECTING', 'COLLECTED', 'RESHIPPING', 'COMPLETED', 'REJECTED', 'WITHDRAWN')),
  CONSTRAINT ck_delivery_claim_status CHECK (status <> 'RESHIPPING' OR claim_type = 'EXCHANGE'),
  CONSTRAINT ck_delivery_claim_reject_reason CHECK ((status = 'REJECTED') = (reject_reason IS NOT NULL)),
  CONSTRAINT ck_delivery_claim_closed_at CHECK ((status IN ('COMPLETED', 'REJECTED', 'WITHDRAWN')) = (closed_at IS NOT NULL)),
  CONSTRAINT ck_delivery_claim_bank_code CHECK ((bank_code IS NULL) = (account_no_enc IS NULL) AND (account_holder IS NULL) = (account_no_enc IS NULL)),
  CONSTRAINT ck_delivery_claim_account_no_enc CHECK (closed_at IS NULL OR account_no_enc IS NULL),
  CONSTRAINT ck_delivery_claim_account_no_enc_2 CHECK (claim_type = 'RETURN' OR account_no_enc IS NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='반품·교환 신청';

-- 반품·교환 회수 정보
CREATE TABLE delivery_claim_pickup (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  claim_no smallint NOT NULL COMMENT '반품·교환 신청 번호',
  pickup_method varchar(20) NOT NULL DEFAULT 'PICKUP' COMMENT '회수 방법',
  pickup_name varchar(50) NOT NULL COMMENT '회수지 보내는 분 이름',
  pickup_phone_enc varchar(255) NOT NULL COMMENT '회수지 보내는 분 연락처(암호화)',
  pickup_zipcode char(5) NOT NULL COMMENT '회수지 우편번호',
  pickup_address1 varchar(200) NOT NULL COMMENT '회수지 기본 주소',
  pickup_address2 varchar(200) NULL COMMENT '회수지 상세 주소',
  carrier_code varchar(20) NULL COMMENT '택배사 코드',
  invoice_no varchar(30) NULL COMMENT '송장 번호',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, claim_no),
  KEY ix_delivery_claim_pickup_invoice (carrier_code, invoice_no, created_at),
  CONSTRAINT ck_delivery_claim_pickup_pickup_method_in CHECK (pickup_method IN ('PICKUP', 'SELF_SEND')),
  CONSTRAINT ck_delivery_claim_pickup_invoice_no CHECK ((carrier_code IS NULL) = (invoice_no IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='반품·교환 회수 정보';

-- 반품·교환 신청 상세
CREATE TABLE delivery_claim_item (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  claim_no smallint NOT NULL COMMENT '반품·교환 신청 번호',
  item_no smallint NOT NULL COMMENT '주문 상세 번호',
  brand_id varchar(30) NOT NULL COMMENT '브랜드 아이디',
  product_code varchar(20) NULL COMMENT '상품 코드',
  exchange_option_no smallint NULL COMMENT '교환 옵션 번호',
  quantity smallint NOT NULL COMMENT '수량',
  accepted_quantity smallint NULL COMMENT '승인 수량',
  restock_qty smallint NULL COMMENT '재입고 수량',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, claim_no, item_no),
  KEY ix_delivery_claim_item_claim (order_no, claim_no, brand_id),
  KEY ix_delivery_claim_item_order_item (order_no, item_no, brand_id),
  KEY ix_delivery_claim_item_option (product_code, exchange_option_no),
  CONSTRAINT ck_delivery_claim_item_exchange_option_no CHECK ((product_code IS NULL) = (exchange_option_no IS NULL)),
  CONSTRAINT ck_delivery_claim_item_quantity CHECK (quantity >= 1),
  CONSTRAINT ck_delivery_claim_item_accepted_quantity CHECK (accepted_quantity IS NULL OR accepted_quantity BETWEEN 0 AND quantity),
  CONSTRAINT ck_delivery_claim_item_restock_qty CHECK (restock_qty IS NULL OR restock_qty BETWEEN 0 AND accepted_quantity)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='반품·교환 신청 상세';

-- 반품·교환 처리 이력
CREATE TABLE delivery_claim_history (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  claim_no smallint NOT NULL COMMENT '반품·교환 신청 번호',
  history_no smallint NOT NULL COMMENT '이력 번호',
  prev_status varchar(20) NULL COMMENT '이전 상태',
  status varchar(20) NOT NULL COMMENT '상태',
  actor_type varchar(20) NOT NULL COMMENT '처리 주체 유형',
  reason varchar(200) NULL COMMENT '변경 사유',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, claim_no, history_no),
  KEY ix_delivery_claim_history_status (status, created_at),
  CONSTRAINT ck_delivery_claim_history_prev_status_in CHECK (prev_status IN ('REQUESTED', 'COLLECTING', 'COLLECTED', 'RESHIPPING', 'COMPLETED', 'REJECTED', 'WITHDRAWN')),
  CONSTRAINT ck_delivery_claim_history_status_in CHECK (status IN ('REQUESTED', 'COLLECTING', 'COLLECTED', 'RESHIPPING', 'COMPLETED', 'REJECTED', 'WITHDRAWN')),
  CONSTRAINT ck_delivery_claim_history_actor_type_in CHECK (actor_type IN ('CUSTOMER', 'BRAND', 'ADMIN', 'SYSTEM'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='반품·교환 처리 이력';

-- 쿠폰
CREATE TABLE coupon (
  coupon_code varchar(30) NOT NULL COMMENT '쿠폰 코드',
  brand_id varchar(30) NULL COMMENT '브랜드 아이디',
  coupon_name varchar(100) NOT NULL COMMENT '쿠폰 이름',
  coupon_type varchar(20) NOT NULL COMMENT '쿠폰 유형',
  discount_type varchar(20) NOT NULL COMMENT '할인 방식 유형',
  discount_value int NOT NULL COMMENT '할인 값',
  max_discount_amount bigint NULL COMMENT '최대 할인 금액',
  min_order_amount bigint NOT NULL DEFAULT 0 COMMENT '최소 주문 금액',
  burden_type varchar(20) NOT NULL COMMENT '비용 부담 유형',
  brand_burden_rate decimal(5,2) NOT NULL DEFAULT 0 COMMENT '브랜드 부담 비율',
  issue_type varchar(20) NOT NULL COMMENT '발급 방식 유형',
  auto_issue_type varchar(20) NULL COMMENT '자동 발급 유형',
  grade_code varchar(20) NULL COMMENT '회원 등급 코드',
  promo_code varchar(30) NULL COMMENT '쿠폰 번호',
  issue_limit_count int NULL COMMENT '총 발급 수량',
  issued_count int NOT NULL DEFAULT 0 COMMENT '발급 수',
  per_member_limit smallint NOT NULL DEFAULT 1 COMMENT '회원당 발급 수',
  issue_start_at datetime NOT NULL COMMENT '발급 시작일시',
  issue_end_at datetime NULL COMMENT '발급 종료일시',
  valid_days smallint NULL COMMENT '사용 가능 일수',
  valid_end_at datetime NULL COMMENT '사용 종료일시',
  status varchar(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '상태',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (coupon_code),
  UNIQUE KEY uk_coupon_promo_code (promo_code),
  KEY ix_coupon_brand (brand_id, status),
  KEY ix_coupon_auto (issue_type, auto_issue_type, status),
  KEY ix_coupon_grade (grade_code),
  CONSTRAINT ck_coupon_coupon_type_in CHECK (coupon_type IN ('PRODUCT', 'CART', 'SHIPPING')),
  CONSTRAINT ck_coupon_discount_type_in CHECK (discount_type IN ('RATE', 'AMOUNT')),
  CONSTRAINT ck_coupon_discount_value CHECK (discount_value > 0 AND (discount_type <> 'RATE' OR discount_value <= 100)),
  CONSTRAINT ck_coupon_burden_type_in CHECK (burden_type IN ('PLATFORM', 'BRAND', 'SHARED')),
  CONSTRAINT ck_coupon_burden_type CHECK (burden_type = 'PLATFORM' OR brand_id IS NOT NULL),
  CONSTRAINT ck_coupon_brand_burden_rate CHECK (brand_burden_rate BETWEEN 0 AND 100),
  CONSTRAINT ck_coupon_issue_type_in CHECK (issue_type IN ('DOWNLOAD', 'AUTO', 'CODE', 'ADMIN')),
  CONSTRAINT ck_coupon_auto_issue_type_in CHECK (auto_issue_type IN ('JOIN', 'BIRTHDAY', 'GRADE', 'REVIEW')),
  CONSTRAINT ck_coupon_auto_issue_type CHECK ((issue_type = 'AUTO') = (auto_issue_type IS NOT NULL)),
  CONSTRAINT ck_coupon_promo_code CHECK ((issue_type = 'CODE') = (promo_code IS NOT NULL)),
  CONSTRAINT ck_coupon_valid_days CHECK ((valid_days IS NULL) <> (valid_end_at IS NULL)),
  CONSTRAINT ck_coupon_status_in CHECK (status IN ('ACTIVE', 'PAUSED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='쿠폰';

-- 쿠폰 적용 대상
CREATE TABLE coupon_target (
  coupon_code varchar(30) NOT NULL COMMENT '쿠폰 코드',
  target_no smallint NOT NULL COMMENT '대상 번호',
  category_code varchar(30) NULL COMMENT '카테고리 코드',
  product_code varchar(20) NULL COMMENT '상품 코드',
  is_excluded char(1) NOT NULL DEFAULT 'N' COMMENT '제외 여부',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (coupon_code, target_no),
  KEY ix_coupon_target_product (product_code),
  KEY ix_coupon_target_category (category_code),
  CONSTRAINT ck_coupon_target_category_code CHECK ((category_code IS NULL) <> (product_code IS NULL)),
  CONSTRAINT ck_coupon_target_is_excluded_yn CHECK (is_excluded IN ('Y', 'N'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='쿠폰 적용 대상';

-- 회원 쿠폰
CREATE TABLE member_coupon (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  member_coupon_no int NOT NULL COMMENT '회원 쿠폰 번호',
  coupon_code varchar(30) NOT NULL COMMENT '쿠폰 코드',
  expires_at datetime NOT NULL COMMENT '만료일시',
  status varchar(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '상태',
  used_at datetime NULL COMMENT '사용일시',
  revoked_at datetime NULL COMMENT '회수일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id, member_coupon_no),
  KEY ix_member_coupon_member (member_id, status, expires_at),
  KEY ix_member_coupon_coupon (coupon_code, member_id),
  KEY ix_member_coupon_expire (status, expires_at),
  CONSTRAINT ck_member_coupon_status_in CHECK (status IN ('ACTIVE', 'USED', 'EXPIRED', 'REVOKED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원 쿠폰';

-- 주문 쿠폰 사용
CREATE TABLE order_coupon (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  use_no smallint NOT NULL COMMENT '사용 번호',
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  member_coupon_no int NOT NULL COMMENT '회원 쿠폰 번호',
  discount_amount bigint NOT NULL COMMENT '할인 금액',
  brand_burden_amount bigint NOT NULL DEFAULT 0 COMMENT '브랜드 부담 금액',
  cancel_payment_no smallint NULL COMMENT '취소 결제 번호',
  restored_at datetime NULL COMMENT '복원일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, use_no),
  KEY ix_order_coupon_member_coupon (member_id, member_coupon_no),
  KEY ix_order_coupon_cancel (order_no, cancel_payment_no),
  CONSTRAINT ck_order_coupon_discount_amount CHECK (discount_amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='주문 쿠폰 사용';

-- 주문 상세 쿠폰 배분
CREATE TABLE order_item_coupon (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  item_no smallint NOT NULL COMMENT '주문 상세 번호',
  use_no smallint NOT NULL COMMENT '사용 번호',
  discount_amount bigint NOT NULL COMMENT '할인 금액',
  brand_burden_amount bigint NOT NULL DEFAULT 0 COMMENT '브랜드 부담 금액',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, item_no, use_no),
  KEY ix_order_item_coupon_use (order_no, use_no),
  CONSTRAINT ck_order_item_coupon_discount_amount CHECK (discount_amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='주문 상세 쿠폰 배분';

-- 회원 포인트
CREATE TABLE member_point (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  point_balance int NOT NULL DEFAULT 0 COMMENT '포인트 잔액',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id),
  CONSTRAINT ck_member_point_point_balance CHECK (point_balance >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원 포인트';

-- 포인트 내역
CREATE TABLE member_point_history (
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  history_no int NOT NULL COMMENT '이력 번호',
  change_type varchar(20) NOT NULL COMMENT '변경 유형',
  change_point int NOT NULL COMMENT '변경 포인트',
  after_point_balance int NOT NULL COMMENT '변경 후 포인트 잔액',
  remaining_point int NULL COMMENT '남은 포인트',
  expires_at datetime NULL COMMENT '만료일시',
  order_no varchar(20) NULL COMMENT '주문 번호',
  item_no smallint NULL COMMENT '주문 상세 번호',
  reason varchar(200) NULL COMMENT '변경 사유',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (member_id, history_no),
  KEY ix_member_point_history_expire (member_id, expires_at),
  KEY ix_member_point_history_expires (expires_at),
  KEY ix_member_point_history_order (order_no, item_no),
  CONSTRAINT ck_member_point_history_change_type_in CHECK (change_type IN ('EARN_ORDER', 'EARN_REVIEW', 'EARN_EVENT', 'USE', 'USE_CANCEL', 'EARN_CANCEL', 'EXPIRE', 'ADMIN')),
  CONSTRAINT ck_member_point_history_change_point CHECK (change_point <> 0),
  CONSTRAINT ck_member_point_history_after_point_balance CHECK (after_point_balance >= 0),
  CONSTRAINT ck_member_point_history_remaining_point CHECK (remaining_point IS NULL OR remaining_point BETWEEN 0 AND change_point),
  CONSTRAINT ck_member_point_history_item_no CHECK (item_no IS NULL OR order_no IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='포인트 내역';

-- 상품 리뷰
CREATE TABLE product_review (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  item_no smallint NOT NULL COMMENT '주문 상세 번호',
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  rating tinyint NOT NULL COMMENT '별점',
  content text NOT NULL COMMENT '리뷰 내용',
  size_fit_type varchar(20) NULL COMMENT '사이즈 평가 유형',
  width_fit_type varchar(20) NULL COMMENT '발볼 평가 유형',
  height_cm smallint NULL COMMENT '회원 키(cm)',
  weight_kg smallint NULL COMMENT '회원 몸무게(kg)',
  top_size varchar(10) NULL COMMENT '회원 평소 상의 사이즈',
  bottom_size varchar(10) NULL COMMENT '회원 평소 하의 사이즈',
  shoe_size_mm smallint NULL COMMENT '회원 평소 신발 사이즈(mm)',
  is_body_public char(1) NOT NULL COMMENT '체형 공개 여부',
  is_photo_review char(1) NOT NULL DEFAULT 'N' COMMENT '포토 리뷰 여부',
  helpful_count int NOT NULL DEFAULT 0 COMMENT '도움돼요 수',
  status varchar(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '상태',
  hide_reason varchar(200) NULL COMMENT '숨김 사유',
  hidden_at datetime NULL COMMENT '숨김일시',
  deleted_at datetime NULL COMMENT '삭제일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, item_no),
  KEY ix_product_review_product (product_code, status, created_at),
  KEY ix_product_review_photo (product_code, status, is_photo_review, created_at),
  KEY ix_product_review_member (member_id, created_at),
  CONSTRAINT ck_product_review_rating CHECK (rating BETWEEN 1 AND 5),
  CONSTRAINT ck_product_review_size_fit_type_in CHECK (size_fit_type IN ('SMALL', 'TRUE_TO_SIZE', 'LARGE')),
  CONSTRAINT ck_product_review_width_fit_type_in CHECK (width_fit_type IN ('NARROW', 'NORMAL', 'WIDE')),
  CONSTRAINT ck_product_review_top_size_in CHECK (top_size IN ('XS', 'S', 'M', 'L', 'XL', 'XXL', 'FREE')),
  CONSTRAINT ck_product_review_is_body_public_yn CHECK (is_body_public IN ('Y', 'N')),
  CONSTRAINT ck_product_review_is_photo_review_yn CHECK (is_photo_review IN ('Y', 'N')),
  CONSTRAINT ck_product_review_status_in CHECK (status IN ('ACTIVE', 'HIDDEN', 'DELETED')),
  CONSTRAINT ck_product_review_hide_reason CHECK ((status = 'HIDDEN') = (hide_reason IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='상품 리뷰';

-- 리뷰 사진
CREATE TABLE product_review_image (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  item_no smallint NOT NULL COMMENT '주문 상세 번호',
  image_no smallint NOT NULL COMMENT '이미지 번호',
  image_url varchar(500) NOT NULL COMMENT '이미지 주소',
  sort_order smallint NOT NULL DEFAULT 0 COMMENT '정렬 순서',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, item_no, image_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='리뷰 사진';

-- 리뷰 브랜드 답글
CREATE TABLE product_review_reply (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  item_no smallint NOT NULL COMMENT '주문 상세 번호',
  reply_content text NOT NULL COMMENT '답글 내용',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, item_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='리뷰 브랜드 답글';

-- 리뷰 도움돼요
CREATE TABLE product_review_helpful (
  order_no varchar(20) NOT NULL COMMENT '주문 번호',
  item_no smallint NOT NULL COMMENT '주문 상세 번호',
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (order_no, item_no, member_id),
  KEY ix_product_review_helpful_member (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='리뷰 도움돼요';

-- 상품 문의
CREATE TABLE product_question (
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  question_no int NOT NULL COMMENT '문의 번호',
  member_id varchar(20) NOT NULL COMMENT '회원 아이디',
  question_type varchar(20) NOT NULL COMMENT '상품 문의 유형',
  question_content text NOT NULL COMMENT '문의 내용',
  is_secret char(1) NOT NULL DEFAULT 'N' COMMENT '비밀글 여부',
  status varchar(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '상태',
  hide_reason varchar(200) NULL COMMENT '숨김 사유',
  hidden_at datetime NULL COMMENT '숨김일시',
  deleted_at datetime NULL COMMENT '삭제일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (product_code, question_no),
  KEY ix_product_question_product (product_code, status, created_at),
  KEY ix_product_question_member (member_id, created_at),
  CONSTRAINT ck_product_question_question_type_in CHECK (question_type IN ('SIZE', 'RESTOCK', 'DELIVERY', 'PRODUCT', 'ETC')),
  CONSTRAINT ck_product_question_is_secret_yn CHECK (is_secret IN ('Y', 'N')),
  CONSTRAINT ck_product_question_status_in CHECK (status IN ('ACTIVE', 'HIDDEN', 'DELETED')),
  CONSTRAINT ck_product_question_status CHECK ((status = 'HIDDEN') = (hidden_at IS NOT NULL) AND (status = 'DELETED') = (deleted_at IS NOT NULL)),
  CONSTRAINT ck_product_question_hide_reason CHECK ((status = 'HIDDEN') = (hide_reason IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='상품 문의';

-- 상품 문의 답변
CREATE TABLE product_question_answer (
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  question_no int NOT NULL COMMENT '문의 번호',
  answer_content text NOT NULL COMMENT '답변 내용',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (product_code, question_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='상품 문의 답변';

-- 공통 코드 그룹
CREATE TABLE common_code_group (
  group_code varchar(40) NOT NULL COMMENT '코드 그룹 코드',
  group_name varchar(50) NOT NULL COMMENT '코드 그룹 이름',
  description varchar(200) NULL COMMENT '설명',
  is_active char(1) NOT NULL DEFAULT 'Y' COMMENT '사용 여부',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (group_code),
  UNIQUE KEY uk_common_code_group_name (group_name),
  CONSTRAINT ck_common_code_group_is_active_yn CHECK (is_active IN ('Y', 'N'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='공통 코드 그룹';

-- 공통 코드
CREATE TABLE common_code (
  group_code varchar(40) NOT NULL COMMENT '코드 그룹 코드',
  code varchar(30) NOT NULL COMMENT '코드',
  code_name varchar(50) NOT NULL COMMENT '코드 이름',
  sort_order smallint NOT NULL DEFAULT 0 COMMENT '정렬 순서',
  is_active char(1) NOT NULL DEFAULT 'Y' COMMENT '사용 여부',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (group_code, code),
  UNIQUE KEY uk_common_code_name (group_code, code_name),
  CONSTRAINT ck_common_code_is_active_yn CHECK (is_active IN ('Y', 'N'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='공통 코드';

-- 운영자
CREATE TABLE admin_user (
  admin_id varchar(20) NOT NULL COMMENT '운영자 아이디',
  password_hash varchar(255) NULL COMMENT '비밀번호(해시)',
  admin_name varchar(50) NOT NULL COMMENT '운영자 이름',
  email varchar(100) NOT NULL COMMENT '이메일',
  role_code varchar(20) NOT NULL COMMENT '운영자 역할 코드',
  otp_secret_enc varchar(255) NULL COMMENT '2차 인증 비밀키(암호화)',
  status varchar(20) NOT NULL DEFAULT 'ACTIVE' COMMENT '상태',
  retired_at datetime NULL COMMENT '퇴사일시',
  password_changed_at datetime NOT NULL COMMENT '비밀번호 변경일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (admin_id),
  UNIQUE KEY uk_admin_user_email (email),
  KEY ix_admin_user_role (role_code),
  CONSTRAINT ck_admin_user_admin_id CHECK (REGEXP_LIKE(admin_id, '^[a-z][a-z0-9_]{3,19}$', 'c')),
  CONSTRAINT ck_admin_user_password_hash CHECK ((status = 'RETIRED') = (password_hash IS NULL)),
  CONSTRAINT ck_admin_user_otp_secret_enc CHECK (status <> 'RETIRED' OR otp_secret_enc IS NULL),
  CONSTRAINT ck_admin_user_status_in CHECK (status IN ('ACTIVE', 'SUSPENDED', 'RETIRED')),
  CONSTRAINT ck_admin_user_retired_at CHECK ((status = 'RETIRED') = (retired_at IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='운영자';

-- 운영자 로그인 상태
CREATE TABLE admin_login (
  admin_id varchar(20) NOT NULL COMMENT '운영자 아이디',
  last_login_at datetime NULL COMMENT '마지막 로그인일시',
  login_fail_count tinyint NOT NULL DEFAULT 0 COMMENT '연속 로그인 실패 횟수',
  locked_at datetime NULL COMMENT '로그인 잠금일시',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (admin_id),
  KEY ix_admin_login_last (last_login_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='운영자 로그인 상태';

-- 운영자 세션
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

-- 운영자 권한 이력
CREATE TABLE admin_role_history (
  admin_id varchar(20) NOT NULL COMMENT '운영자 아이디',
  history_no smallint NOT NULL COMMENT '이력 번호',
  action_type varchar(20) NOT NULL COMMENT '처리 유형',
  prev_role_code varchar(20) NULL COMMENT '이전 운영자 역할 코드',
  role_code varchar(20) NULL COMMENT '운영자 역할 코드',
  reason varchar(200) NOT NULL COMMENT '변경 사유',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (admin_id, history_no),
  KEY ix_admin_role_history_prev (prev_role_code),
  KEY ix_admin_role_history_role (role_code),
  KEY ix_admin_role_history_created (created_at),
  CONSTRAINT ck_admin_role_history_action_type_in CHECK (action_type IN ('GRANT', 'CHANGE', 'REVOKE')),
  CONSTRAINT ck_admin_role_history_prev_role_code CHECK ((action_type = 'GRANT') = (prev_role_code IS NULL)),
  CONSTRAINT ck_admin_role_history_role_code CHECK ((action_type = 'REVOKE') = (role_code IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='운영자 권한 이력';

-- 운영자 접속 기록
CREATE TABLE admin_access_log (
  admin_id varchar(20) NOT NULL COMMENT '운영자 아이디',
  log_no int NOT NULL COMMENT '기록 번호',
  access_type varchar(20) NOT NULL COMMENT '수행 업무 유형',
  member_id varchar(20) NULL COMMENT '회원 아이디',
  order_no varchar(20) NULL COMMENT '주문 번호',
  access_detail varchar(500) NULL COMMENT '수행 내용',
  ip_address varchar(45) NOT NULL COMMENT '접속 IP',
  user_agent varchar(500) NULL COMMENT '접속 환경',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (admin_id, log_no),
  KEY ix_admin_access_log_member (member_id),
  KEY ix_admin_access_log_order (order_no),
  KEY ix_admin_access_log_created (created_at),
  KEY ix_admin_access_log_type (access_type, created_at),
  CONSTRAINT ck_admin_access_log_access_type_in CHECK (access_type IN ('LOGIN', 'LOGIN_FAIL', 'VIEW', 'UNMASK', 'DOWNLOAD', 'UPDATE')),
  CONSTRAINT ck_admin_access_log_member_id CHECK (access_type <> 'UNMASK' OR member_id IS NOT NULL OR order_no IS NOT NULL),
  CONSTRAINT ck_admin_access_log_access_detail CHECK (access_type NOT IN ('UNMASK', 'DOWNLOAD') OR access_detail IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='운영자 접속 기록';

-- 운영자 역할
CREATE TABLE admin_role (
  role_code varchar(20) NOT NULL COMMENT '운영자 역할 코드',
  role_name varchar(50) NOT NULL COMMENT '운영자 역할 이름',
  description varchar(200) NULL COMMENT '설명',
  sort_order smallint NOT NULL DEFAULT 0 COMMENT '정렬 순서',
  is_active char(1) NOT NULL DEFAULT 'Y' COMMENT '사용 여부',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (role_code),
  UNIQUE KEY uk_admin_role_name (role_name),
  CONSTRAINT ck_admin_role_is_active_yn CHECK (is_active IN ('Y', 'N'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='운영자 역할';

-- 운영자 역할 권한
CREATE TABLE admin_role_permission (
  role_code varchar(20) NOT NULL COMMENT '운영자 역할 코드',
  permission_type varchar(30) NOT NULL COMMENT '운영자 권한 유형',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (role_code, permission_type),
  CONSTRAINT ck_admin_role_permission_permission_type_in CHECK (permission_type IN ('MEMBER_VIEW', 'MEMBER_MANAGE', 'PERSONAL_UNMASK', 'PERSONAL_DOWNLOAD', 'ORDER_MANAGE', 'PRODUCT_INSPECT', 'SELLER_MANAGE', 'SETTLEMENT_MANAGE', 'REVIEW_HIDE', 'BENEFIT_MANAGE', 'ADMIN_MANAGE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='운영자 역할 권한';

-- 일별 방문
CREATE TABLE visit_daily (
  visit_date date NOT NULL COMMENT '방문일',
  visitor_key char(36) NOT NULL COMMENT '방문자 키',
  page_view_count int NOT NULL DEFAULT 1 COMMENT '페이지뷰 수',
  visit_channel varchar(20) NOT NULL COMMENT '방문 경로',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (visit_date, visitor_key),
  CONSTRAINT ck_visit_daily_page_view_count CHECK (page_view_count >= 1),
  CONSTRAINT ck_visit_daily_visit_channel_in CHECK (visit_channel IN ('PC_WEB', 'MOBILE_WEB', 'APP_IOS', 'APP_ANDROID'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='일별 방문';

-- 일별 화면 체류
CREATE TABLE visit_page_daily (
  visit_date date NOT NULL COMMENT '방문일',
  page_type varchar(20) NOT NULL COMMENT '화면 유형',
  view_count int NOT NULL DEFAULT 0 COMMENT '조회 수',
  stay_seconds bigint NOT NULL DEFAULT 0 COMMENT '머문 시간',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (visit_date, page_type),
  CONSTRAINT ck_visit_page_daily_page_type_in CHECK (page_type IN ('MAIN', 'LIST', 'PRODUCT', 'SEARCH', 'BRAND', 'TASTE', 'CART', 'ORDER', 'MYPAGE', 'LOGIN', 'ETC')),
  CONSTRAINT ck_visit_page_daily_view_count CHECK (view_count >= 0),
  CONSTRAINT ck_visit_page_daily_stay_seconds CHECK (stay_seconds >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='일별 화면 체류';

-- 일별 상품 체류
CREATE TABLE visit_product_daily (
  visit_date date NOT NULL COMMENT '방문일',
  product_code varchar(20) NOT NULL COMMENT '상품 코드',
  view_count int NOT NULL DEFAULT 0 COMMENT '조회 수',
  stay_seconds bigint NOT NULL DEFAULT 0 COMMENT '머문 시간',
  created_by varchar(30) NOT NULL COMMENT '등록자',
  updated_by varchar(30) NOT NULL COMMENT '수정자',
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '등록일시',
  updated_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정일시',
  PRIMARY KEY (visit_date, product_code),
  KEY ix_visit_product_daily_product (product_code),
  CONSTRAINT ck_visit_product_daily_view_count CHECK (view_count >= 0),
  CONSTRAINT ck_visit_product_daily_stay_seconds CHECK (stay_seconds >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='일별 상품 체류';

-- 쇼핑몰 매출 목표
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

-- 외래 키
ALTER TABLE member_login ADD CONSTRAINT fk_member_login_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE member_social_account ADD CONSTRAINT fk_member_social_account_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE member_body ADD CONSTRAINT fk_member_body_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE member_address ADD CONSTRAINT fk_member_address_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE member_refund_account ADD CONSTRAINT fk_member_refund_account_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE member_withdrawal ADD CONSTRAINT fk_member_withdrawal_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id);
ALTER TABLE member_account ADD CONSTRAINT fk_member_account_member_grade FOREIGN KEY (grade_code) REFERENCES member_grade (grade_code);
ALTER TABLE member_grade_benefit ADD CONSTRAINT fk_member_grade_benefit_member_grade FOREIGN KEY (grade_code) REFERENCES member_grade (grade_code) ON DELETE CASCADE;
ALTER TABLE member_grade_history ADD CONSTRAINT fk_member_grade_history_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE member_grade_history ADD CONSTRAINT fk_member_grade_history_member_grade FOREIGN KEY (grade_code) REFERENCES member_grade (grade_code);
ALTER TABLE member_grade_history ADD CONSTRAINT fk_member_grade_history_member_grade_2 FOREIGN KEY (prev_grade_code) REFERENCES member_grade (grade_code);
ALTER TABLE member_status_history ADD CONSTRAINT fk_member_status_history_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE member_login_history ADD CONSTRAINT fk_member_login_history_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE member_session ADD CONSTRAINT fk_member_session_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE member_token ADD CONSTRAINT fk_member_token_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE member_password_history ADD CONSTRAINT fk_member_password_history_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE member_style ADD CONSTRAINT fk_member_style_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE member_style ADD CONSTRAINT fk_member_style_style FOREIGN KEY (style_code) REFERENCES style (style_code);
ALTER TABLE product_category ADD CONSTRAINT fk_product_category_product_category FOREIGN KEY (parent_code) REFERENCES product_category (category_code);
ALTER TABLE brand ADD CONSTRAINT fk_brand_seller FOREIGN KEY (seller_id) REFERENCES seller (seller_id);
ALTER TABLE brand_status_history ADD CONSTRAINT fk_brand_status_history_brand FOREIGN KEY (brand_id) REFERENCES brand (brand_id) ON DELETE CASCADE;
ALTER TABLE brand_like ADD CONSTRAINT fk_brand_like_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE brand_like ADD CONSTRAINT fk_brand_like_brand FOREIGN KEY (brand_id) REFERENCES brand (brand_id) ON DELETE CASCADE;
ALTER TABLE seller_status_history ADD CONSTRAINT fk_seller_status_history_seller FOREIGN KEY (seller_id) REFERENCES seller (seller_id) ON DELETE CASCADE;
ALTER TABLE brand_user ADD CONSTRAINT fk_brand_user_seller FOREIGN KEY (seller_id) REFERENCES seller (seller_id);
ALTER TABLE brand_user_login ADD CONSTRAINT fk_brand_user_login_brand_user FOREIGN KEY (brand_user_id) REFERENCES brand_user (brand_user_id) ON DELETE CASCADE;
ALTER TABLE brand_user_session ADD CONSTRAINT fk_brand_user_session_brand_user FOREIGN KEY (brand_user_id) REFERENCES brand_user (brand_user_id) ON DELETE CASCADE;
ALTER TABLE brand_user_brand ADD CONSTRAINT fk_brand_user_brand_brand_user FOREIGN KEY (brand_user_id, seller_id) REFERENCES brand_user (brand_user_id, seller_id) ON DELETE CASCADE;
ALTER TABLE brand_user_brand ADD CONSTRAINT fk_brand_user_brand_brand FOREIGN KEY (brand_id, seller_id) REFERENCES brand (brand_id, seller_id);
ALTER TABLE brand_user_access_log ADD CONSTRAINT fk_brand_user_access_log_brand_user FOREIGN KEY (brand_user_id) REFERENCES brand_user (brand_user_id);
ALTER TABLE brand_user_access_log ADD CONSTRAINT fk_brand_user_access_log_orders FOREIGN KEY (order_no) REFERENCES orders (order_no);
ALTER TABLE brand_shipping_policy ADD CONSTRAINT fk_brand_shipping_policy_brand FOREIGN KEY (brand_id) REFERENCES brand (brand_id) ON DELETE CASCADE;
ALTER TABLE settlement ADD CONSTRAINT fk_settlement_seller FOREIGN KEY (seller_id) REFERENCES seller (seller_id);
ALTER TABLE settlement_item ADD CONSTRAINT fk_settlement_item_settlement FOREIGN KEY (seller_id, settle_ym) REFERENCES settlement (seller_id, settle_ym);
ALTER TABLE settlement_item ADD CONSTRAINT fk_settlement_item_brand FOREIGN KEY (brand_id, seller_id) REFERENCES brand (brand_id, seller_id);
ALTER TABLE settlement_item ADD CONSTRAINT fk_settlement_item_order_item FOREIGN KEY (order_no, item_no, brand_id) REFERENCES order_item (order_no, item_no, brand_id);
ALTER TABLE settlement_item ADD CONSTRAINT fk_settlement_item_order_brand FOREIGN KEY (order_no, brand_id) REFERENCES order_brand (order_no, brand_id);
ALTER TABLE settlement_item ADD CONSTRAINT fk_settlement_item_delivery_claim FOREIGN KEY (order_no, claim_no, brand_id) REFERENCES delivery_claim (order_no, claim_no, brand_id);
ALTER TABLE settlement_item ADD CONSTRAINT fk_settlement_item_payment FOREIGN KEY (order_no, cancel_payment_no) REFERENCES payment (order_no, payment_no);
ALTER TABLE seller_commission ADD CONSTRAINT fk_seller_commission_seller FOREIGN KEY (seller_id) REFERENCES seller (seller_id);
ALTER TABLE seller_settle_account ADD CONSTRAINT fk_seller_settle_account_seller FOREIGN KEY (seller_id) REFERENCES seller (seller_id) ON DELETE CASCADE;
ALTER TABLE brand_sales_goal ADD CONSTRAINT fk_brand_sales_goal_brand FOREIGN KEY (brand_id) REFERENCES brand (brand_id) ON DELETE CASCADE;
ALTER TABLE product ADD CONSTRAINT fk_product_brand FOREIGN KEY (brand_id) REFERENCES brand (brand_id);
ALTER TABLE product ADD CONSTRAINT fk_product_product_category FOREIGN KEY (category_code) REFERENCES product_category (category_code);
ALTER TABLE product_color ADD CONSTRAINT fk_product_color_product FOREIGN KEY (product_code) REFERENCES product (product_code) ON DELETE CASCADE;
ALTER TABLE product_color ADD CONSTRAINT fk_product_color_product_std_color FOREIGN KEY (color_code) REFERENCES product_std_color (color_code);
ALTER TABLE product_option ADD CONSTRAINT fk_product_option_product FOREIGN KEY (product_code) REFERENCES product (product_code) ON DELETE CASCADE;
ALTER TABLE product_option ADD CONSTRAINT fk_product_option_product_color FOREIGN KEY (product_code, color_no) REFERENCES product_color (product_code, color_no);
ALTER TABLE product_image ADD CONSTRAINT fk_product_image_product FOREIGN KEY (product_code) REFERENCES product (product_code) ON DELETE CASCADE;
ALTER TABLE product_image ADD CONSTRAINT fk_product_image_product_color FOREIGN KEY (product_code, color_no) REFERENCES product_color (product_code, color_no);
ALTER TABLE product_label_image ADD CONSTRAINT fk_product_label_image_product FOREIGN KEY (product_code) REFERENCES product (product_code) ON DELETE CASCADE;
ALTER TABLE product_material ADD CONSTRAINT fk_product_material_product FOREIGN KEY (product_code) REFERENCES product (product_code) ON DELETE CASCADE;
ALTER TABLE product_material ADD CONSTRAINT fk_product_material_product_std_material FOREIGN KEY (material_code) REFERENCES product_std_material (material_code);
ALTER TABLE product_care ADD CONSTRAINT fk_product_care_product FOREIGN KEY (product_code) REFERENCES product (product_code) ON DELETE CASCADE;
ALTER TABLE product_care ADD CONSTRAINT fk_product_care_product_std_care FOREIGN KEY (care_code, care_group_type) REFERENCES product_std_care (care_code, care_group_type);
ALTER TABLE product_detail ADD CONSTRAINT fk_product_detail_product FOREIGN KEY (product_code) REFERENCES product (product_code) ON DELETE CASCADE;
ALTER TABLE product_stat ADD CONSTRAINT fk_product_stat_product FOREIGN KEY (product_code) REFERENCES product (product_code) ON DELETE CASCADE;
ALTER TABLE product_notice ADD CONSTRAINT fk_product_notice_product FOREIGN KEY (product_code) REFERENCES product (product_code) ON DELETE CASCADE;
ALTER TABLE product_like ADD CONSTRAINT fk_product_like_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE product_like ADD CONSTRAINT fk_product_like_product FOREIGN KEY (product_code) REFERENCES product (product_code) ON DELETE CASCADE;
ALTER TABLE product_restock_alert ADD CONSTRAINT fk_product_restock_alert_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE product_restock_alert ADD CONSTRAINT fk_product_restock_alert_product_option FOREIGN KEY (product_code, option_no) REFERENCES product_option (product_code, option_no) ON DELETE CASCADE;
ALTER TABLE search_log ADD CONSTRAINT fk_search_log_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE product_inspect_history ADD CONSTRAINT fk_product_inspect_history_product FOREIGN KEY (product_code) REFERENCES product (product_code) ON DELETE CASCADE;
ALTER TABLE product_size ADD CONSTRAINT fk_product_size_product FOREIGN KEY (product_code) REFERENCES product (product_code) ON DELETE CASCADE;
ALTER TABLE product_option ADD CONSTRAINT fk_product_option_product_size FOREIGN KEY (product_code, size_no) REFERENCES product_size (product_code, size_no);
ALTER TABLE product_category_measure_item ADD CONSTRAINT fk_product_category_measure_item_product_category FOREIGN KEY (category_code) REFERENCES product_category (category_code) ON DELETE CASCADE;
ALTER TABLE product_category_measure_item ADD CONSTRAINT fk_product_category_measure_item_product_measure_item FOREIGN KEY (measure_item_code) REFERENCES product_measure_item (measure_item_code);
ALTER TABLE product_size_measure ADD CONSTRAINT fk_product_size_measure_product_size FOREIGN KEY (product_code, size_no) REFERENCES product_size (product_code, size_no) ON DELETE CASCADE;
ALTER TABLE product_size_measure ADD CONSTRAINT fk_product_size_measure_product_measure_item FOREIGN KEY (measure_item_code) REFERENCES product_measure_item (measure_item_code);
ALTER TABLE product_option_stock ADD CONSTRAINT fk_product_option_stock_product_option FOREIGN KEY (product_code, option_no) REFERENCES product_option (product_code, option_no) ON DELETE CASCADE;
ALTER TABLE product_stock_history ADD CONSTRAINT fk_product_stock_history_product_option_stock FOREIGN KEY (product_code, option_no) REFERENCES product_option_stock (product_code, option_no);
ALTER TABLE product_stock_history ADD CONSTRAINT fk_product_stock_history_order_item FOREIGN KEY (order_no, item_no) REFERENCES order_item (order_no, item_no);
ALTER TABLE product_stock_history ADD CONSTRAINT fk_product_stock_history_delivery_claim_item FOREIGN KEY (order_no, claim_no, item_no) REFERENCES delivery_claim_item (order_no, claim_no, item_no);
ALTER TABLE product_stock_history ADD CONSTRAINT fk_product_stock_history_payment_cancel_item FOREIGN KEY (order_no, cancel_payment_no, item_no) REFERENCES payment_cancel_item (order_no, payment_no, item_no);
ALTER TABLE cart_item ADD CONSTRAINT fk_cart_item_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE cart_item ADD CONSTRAINT fk_cart_item_product_option FOREIGN KEY (product_code, option_no) REFERENCES product_option (product_code, option_no) ON DELETE CASCADE;
ALTER TABLE orders ADD CONSTRAINT fk_orders_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id);
ALTER TABLE order_delivery ADD CONSTRAINT fk_order_delivery_orders FOREIGN KEY (order_no) REFERENCES orders (order_no);
ALTER TABLE order_delivery_history ADD CONSTRAINT fk_order_delivery_history_order_delivery FOREIGN KEY (order_no) REFERENCES order_delivery (order_no);
ALTER TABLE order_brand ADD CONSTRAINT fk_order_brand_orders FOREIGN KEY (order_no) REFERENCES orders (order_no);
ALTER TABLE order_brand ADD CONSTRAINT fk_order_brand_brand FOREIGN KEY (brand_id) REFERENCES brand (brand_id);
ALTER TABLE order_item ADD CONSTRAINT fk_order_item_orders FOREIGN KEY (order_no) REFERENCES orders (order_no);
ALTER TABLE order_item ADD CONSTRAINT fk_order_item_order_brand FOREIGN KEY (order_no, brand_id) REFERENCES order_brand (order_no, brand_id);
ALTER TABLE order_item ADD CONSTRAINT fk_order_item_product_option FOREIGN KEY (product_code, option_no) REFERENCES product_option (product_code, option_no);
ALTER TABLE order_item_history ADD CONSTRAINT fk_order_item_history_order_item FOREIGN KEY (order_no, item_no) REFERENCES order_item (order_no, item_no);
ALTER TABLE payment ADD CONSTRAINT fk_payment_orders FOREIGN KEY (order_no) REFERENCES orders (order_no);
ALTER TABLE payment_card ADD CONSTRAINT fk_payment_card_payment FOREIGN KEY (order_no, payment_no) REFERENCES payment (order_no, payment_no);
ALTER TABLE payment_vaccount ADD CONSTRAINT fk_payment_vaccount_payment FOREIGN KEY (order_no, payment_no) REFERENCES payment (order_no, payment_no);
ALTER TABLE payment ADD CONSTRAINT fk_payment_payment FOREIGN KEY (order_no, orig_payment_no) REFERENCES payment (order_no, payment_no);
ALTER TABLE payment_cancel_item ADD CONSTRAINT fk_payment_cancel_item_payment FOREIGN KEY (order_no, payment_no) REFERENCES payment (order_no, payment_no);
ALTER TABLE payment_cancel_item ADD CONSTRAINT fk_payment_cancel_item_order_item FOREIGN KEY (order_no, item_no) REFERENCES order_item (order_no, item_no);
ALTER TABLE payment_cash_receipt ADD CONSTRAINT fk_payment_cash_receipt_payment FOREIGN KEY (order_no, payment_no) REFERENCES payment (order_no, payment_no);
ALTER TABLE payment_cash_receipt ADD CONSTRAINT fk_payment_cash_receipt_payment_2 FOREIGN KEY (order_no, cancel_payment_no) REFERENCES payment (order_no, payment_no);
ALTER TABLE delivery_shipment ADD CONSTRAINT fk_delivery_shipment_order_brand FOREIGN KEY (order_no, brand_id) REFERENCES order_brand (order_no, brand_id);
ALTER TABLE delivery_shipment ADD CONSTRAINT fk_delivery_shipment_delivery_carrier FOREIGN KEY (carrier_code) REFERENCES delivery_carrier (carrier_code);
ALTER TABLE delivery_shipment_item ADD CONSTRAINT fk_delivery_shipment_item_delivery_shipment FOREIGN KEY (order_no, shipment_no, brand_id) REFERENCES delivery_shipment (order_no, shipment_no, brand_id);
ALTER TABLE delivery_shipment_item ADD CONSTRAINT fk_delivery_shipment_item_order_item FOREIGN KEY (order_no, item_no, brand_id) REFERENCES order_item (order_no, item_no, brand_id);
ALTER TABLE delivery_tracking ADD CONSTRAINT fk_delivery_tracking_delivery_shipment FOREIGN KEY (order_no, shipment_no) REFERENCES delivery_shipment (order_no, shipment_no);
ALTER TABLE delivery_shipment ADD CONSTRAINT fk_delivery_shipment_delivery_claim FOREIGN KEY (order_no, claim_no) REFERENCES delivery_claim (order_no, claim_no);
ALTER TABLE delivery_claim ADD CONSTRAINT fk_delivery_claim_order_brand FOREIGN KEY (order_no, brand_id) REFERENCES order_brand (order_no, brand_id);
ALTER TABLE delivery_claim_pickup ADD CONSTRAINT fk_delivery_claim_pickup_delivery_claim FOREIGN KEY (order_no, claim_no) REFERENCES delivery_claim (order_no, claim_no);
ALTER TABLE delivery_claim_pickup ADD CONSTRAINT fk_delivery_claim_pickup_delivery_carrier FOREIGN KEY (carrier_code) REFERENCES delivery_carrier (carrier_code);
ALTER TABLE delivery_claim_item ADD CONSTRAINT fk_delivery_claim_item_delivery_claim FOREIGN KEY (order_no, claim_no, brand_id) REFERENCES delivery_claim (order_no, claim_no, brand_id);
ALTER TABLE delivery_claim_item ADD CONSTRAINT fk_delivery_claim_item_order_item FOREIGN KEY (order_no, item_no, brand_id) REFERENCES order_item (order_no, item_no, brand_id);
ALTER TABLE delivery_claim_item ADD CONSTRAINT fk_delivery_claim_item_product_option FOREIGN KEY (product_code, exchange_option_no) REFERENCES product_option (product_code, option_no);
ALTER TABLE delivery_claim_history ADD CONSTRAINT fk_delivery_claim_history_delivery_claim FOREIGN KEY (order_no, claim_no) REFERENCES delivery_claim (order_no, claim_no);
ALTER TABLE payment ADD CONSTRAINT fk_payment_delivery_claim FOREIGN KEY (order_no, claim_no) REFERENCES delivery_claim (order_no, claim_no);
ALTER TABLE order_cancel_request ADD CONSTRAINT fk_order_cancel_request_order_brand FOREIGN KEY (order_no, brand_id) REFERENCES order_brand (order_no, brand_id);
ALTER TABLE order_cancel_request_item ADD CONSTRAINT fk_order_cancel_request_item_order_cancel_request FOREIGN KEY (order_no, cancel_request_no, brand_id) REFERENCES order_cancel_request (order_no, cancel_request_no, brand_id);
ALTER TABLE order_cancel_request_item ADD CONSTRAINT fk_order_cancel_request_item_order_item FOREIGN KEY (order_no, item_no, brand_id) REFERENCES order_item (order_no, item_no, brand_id);
ALTER TABLE payment ADD CONSTRAINT fk_payment_order_cancel_request FOREIGN KEY (order_no, cancel_request_no) REFERENCES order_cancel_request (order_no, cancel_request_no);
ALTER TABLE order_cancel_request_history ADD CONSTRAINT fk_order_cancel_request_history_order_cancel_request FOREIGN KEY (order_no, cancel_request_no) REFERENCES order_cancel_request (order_no, cancel_request_no);
ALTER TABLE order_cancel_request_history ADD CONSTRAINT fk_order_cancel_request_history_payment FOREIGN KEY (order_no, cancel_payment_no) REFERENCES payment (order_no, payment_no);
ALTER TABLE product_review ADD CONSTRAINT fk_product_review_order_item FOREIGN KEY (order_no, item_no) REFERENCES order_item (order_no, item_no);
ALTER TABLE product_review ADD CONSTRAINT fk_product_review_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id);
ALTER TABLE product_review ADD CONSTRAINT fk_product_review_product FOREIGN KEY (product_code) REFERENCES product (product_code);
ALTER TABLE product_review_image ADD CONSTRAINT fk_product_review_image_product_review FOREIGN KEY (order_no, item_no) REFERENCES product_review (order_no, item_no) ON DELETE CASCADE;
ALTER TABLE product_review_reply ADD CONSTRAINT fk_product_review_reply_product_review FOREIGN KEY (order_no, item_no) REFERENCES product_review (order_no, item_no) ON DELETE CASCADE;
ALTER TABLE product_review_helpful ADD CONSTRAINT fk_product_review_helpful_product_review FOREIGN KEY (order_no, item_no) REFERENCES product_review (order_no, item_no) ON DELETE CASCADE;
ALTER TABLE product_review_helpful ADD CONSTRAINT fk_product_review_helpful_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE product_question ADD CONSTRAINT fk_product_question_product FOREIGN KEY (product_code) REFERENCES product (product_code);
ALTER TABLE product_question ADD CONSTRAINT fk_product_question_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id);
ALTER TABLE product_question_answer ADD CONSTRAINT fk_product_question_answer_product_question FOREIGN KEY (product_code, question_no) REFERENCES product_question (product_code, question_no) ON DELETE CASCADE;
ALTER TABLE member_terms_agreement ADD CONSTRAINT fk_member_terms_agreement_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE member_terms_agreement ADD CONSTRAINT fk_member_terms_agreement_terms FOREIGN KEY (terms_type, version) REFERENCES terms (terms_type, version);
ALTER TABLE member_notification_setting ADD CONSTRAINT fk_member_notification_setting_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE order_terms_agreement ADD CONSTRAINT fk_order_terms_agreement_orders FOREIGN KEY (order_no) REFERENCES orders (order_no);
ALTER TABLE order_terms_agreement ADD CONSTRAINT fk_order_terms_agreement_terms FOREIGN KEY (terms_type, version) REFERENCES terms (terms_type, version);
ALTER TABLE coupon ADD CONSTRAINT fk_coupon_brand FOREIGN KEY (brand_id) REFERENCES brand (brand_id);
ALTER TABLE coupon ADD CONSTRAINT fk_coupon_member_grade FOREIGN KEY (grade_code) REFERENCES member_grade (grade_code);
ALTER TABLE coupon_target ADD CONSTRAINT fk_coupon_target_coupon FOREIGN KEY (coupon_code) REFERENCES coupon (coupon_code) ON DELETE CASCADE;
ALTER TABLE coupon_target ADD CONSTRAINT fk_coupon_target_product FOREIGN KEY (product_code) REFERENCES product (product_code);
ALTER TABLE coupon_target ADD CONSTRAINT fk_coupon_target_product_category FOREIGN KEY (category_code) REFERENCES product_category (category_code);
ALTER TABLE member_coupon ADD CONSTRAINT fk_member_coupon_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE member_coupon ADD CONSTRAINT fk_member_coupon_coupon FOREIGN KEY (coupon_code) REFERENCES coupon (coupon_code);
ALTER TABLE order_coupon ADD CONSTRAINT fk_order_coupon_orders FOREIGN KEY (order_no) REFERENCES orders (order_no);
ALTER TABLE order_coupon ADD CONSTRAINT fk_order_coupon_member_coupon FOREIGN KEY (member_id, member_coupon_no) REFERENCES member_coupon (member_id, member_coupon_no);
ALTER TABLE order_coupon ADD CONSTRAINT fk_order_coupon_payment FOREIGN KEY (order_no, cancel_payment_no) REFERENCES payment (order_no, payment_no);
ALTER TABLE order_item_coupon ADD CONSTRAINT fk_order_item_coupon_order_item FOREIGN KEY (order_no, item_no) REFERENCES order_item (order_no, item_no);
ALTER TABLE order_item_coupon ADD CONSTRAINT fk_order_item_coupon_order_coupon FOREIGN KEY (order_no, use_no) REFERENCES order_coupon (order_no, use_no);
ALTER TABLE member_point ADD CONSTRAINT fk_member_point_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE member_point_history ADD CONSTRAINT fk_member_point_history_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id) ON DELETE CASCADE;
ALTER TABLE member_point_history ADD CONSTRAINT fk_member_point_history_orders FOREIGN KEY (order_no) REFERENCES orders (order_no);
ALTER TABLE member_point_history ADD CONSTRAINT fk_member_point_history_order_item FOREIGN KEY (order_no, item_no) REFERENCES order_item (order_no, item_no);
ALTER TABLE common_code ADD CONSTRAINT fk_common_code_common_code_group FOREIGN KEY (group_code) REFERENCES common_code_group (group_code);
ALTER TABLE admin_user ADD CONSTRAINT fk_admin_user_admin_role FOREIGN KEY (role_code) REFERENCES admin_role (role_code);
ALTER TABLE admin_login ADD CONSTRAINT fk_admin_login_admin_user FOREIGN KEY (admin_id) REFERENCES admin_user (admin_id);
ALTER TABLE admin_session ADD CONSTRAINT fk_admin_session_admin_user FOREIGN KEY (admin_id) REFERENCES admin_user (admin_id) ON DELETE CASCADE;
ALTER TABLE admin_role_history ADD CONSTRAINT fk_admin_role_history_admin_user FOREIGN KEY (admin_id) REFERENCES admin_user (admin_id);
ALTER TABLE admin_role_history ADD CONSTRAINT fk_admin_role_history_admin_role FOREIGN KEY (prev_role_code) REFERENCES admin_role (role_code);
ALTER TABLE admin_role_history ADD CONSTRAINT fk_admin_role_history_admin_role_2 FOREIGN KEY (role_code) REFERENCES admin_role (role_code);
ALTER TABLE admin_access_log ADD CONSTRAINT fk_admin_access_log_admin_user FOREIGN KEY (admin_id) REFERENCES admin_user (admin_id);
ALTER TABLE admin_access_log ADD CONSTRAINT fk_admin_access_log_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id);
ALTER TABLE admin_access_log ADD CONSTRAINT fk_admin_access_log_orders FOREIGN KEY (order_no) REFERENCES orders (order_no);
ALTER TABLE admin_role_permission ADD CONSTRAINT fk_admin_role_permission_admin_role FOREIGN KEY (role_code) REFERENCES admin_role (role_code);
ALTER TABLE visit_product_daily ADD CONSTRAINT fk_visit_product_daily_product FOREIGN KEY (product_code) REFERENCES product (product_code) ON DELETE CASCADE;
