-- 패션 브랜드 입점형 쇼핑몰 기초 데이터 (기준표 + 예시 데이터)
-- 자동 생성: tools/design-doc/sql.js (원본 docs/erd.dbml, docs/seed/*.json, docs/common-code.json). 직접 고치지 말고 npm run sql
-- MySQL 8.0.16 이상 (CHECK 제약), utf8mb4 / utf8mb4_0900_ai_ci
SET NAMES utf8mb4;
-- schema.sql 다음에 실행. FK 순서대로 넣음
START TRANSACTION;

-- 회원 등급 (4행)
INSERT INTO member_grade (grade_code, grade_name, grade_level, min_score, point_rate, slogan, is_active, created_by) VALUES
  ('GREEN', 'GREEN', 1, 0, 0.5, '처음 발견한 나만의 컨셉', 'Y', 'admin01'),
  ('BLUE', 'BLUE', 2, 200000, 1, '취향이 쌓이는 중', 'Y', 'admin01'),
  ('GOLD', 'GOLD', 3, 600000, 1.5, '스타일을 아는 사람', 'Y', 'admin01'),
  ('BLACK', 'BLACK', 4, 1500000, 2, '가장 먼저 만나는 컬렉션', 'Y', 'admin01');

-- 회원 (3행)
INSERT INTO member_account (member_id, password_hash, member_name, nickname, email, phone_enc, phone_hash, birth_date, gender, profile_image_url, ci_hash, join_method, join_channel, verified_at, email_verified_at, grade_code, status, withdrawn_at, created_at) VALUES
  ('jiwoo01', '$2b$10$J1wooExampleHashOnlyForSeedData0000000000000000000000', '김지우', '지우의옷장', 'jiwoo01@example.com', 'ENC(AES256:jiwoo01-phone)', 'hmac-phone-jiwoo01', '1996-04-12', 'F', 'https://cdn.example.com/profile/jiwoo01.jpg', 'hmac-ci-jiwoo01', 'EMAIL', 'PC_WEB', '2026-03-02 10:00:00', '2026-03-02 10:05:00', 'BLUE', 'ACTIVE', DEFAULT, '2026-03-02 10:00:00'),
  ('minseo22', DEFAULT, '이민서', '민서', 'minseo22@example.com', 'ENC(AES256:minseo22-phone)', 'hmac-phone-minseo22', '2001-09-30', 'F', DEFAULT, 'hmac-ci-minseo22', 'KAKAO', 'APP_IOS', '2026-06-15 21:10:00', '2026-06-15 21:10:00', 'GREEN', 'ACTIVE', DEFAULT, '2026-06-15 21:10:00'),
  ('olduser9', DEFAULT, '탈퇴회원', 'deleted_olduser9', 'withdrawn_olduser9@deleted.local', DEFAULT, DEFAULT, '1990-01-05', 'M', DEFAULT, DEFAULT, 'EMAIL', 'MOBILE_WEB', '2026-04-01 12:00:00', DEFAULT, 'GREEN', 'WITHDRAWN', '2026-10-10 09:00:00', '2026-04-01 12:00:00');

-- 회원 로그인 상태 (2행)
INSERT INTO member_login (member_id, last_login_at, login_fail_count) VALUES
  ('jiwoo01', '2026-11-30 09:12:00', 0),
  ('minseo22', '2026-11-29 22:40:00', 0);

-- 회원 체형 (2행)
INSERT INTO member_body (member_id, height_cm, weight_kg, top_size, bottom_size, shoe_size_mm, is_review_public) VALUES
  ('jiwoo01', 165, 52, 'S', '26', 240, 'Y'),
  ('minseo22', 160, DEFAULT, 'M', DEFAULT, 235, 'N');

-- 회원 환불 계좌 (1행)
INSERT INTO member_refund_account (member_id, bank_code, account_no_enc, account_holder, holder_verified_at) VALUES
  ('minseo22', '088', 'ENC(AES256:minseo22-account)', '이민서', '2026-11-27 10:00:00');

-- 회원 탈퇴 정보 (1행)
INSERT INTO member_withdrawal (member_id, withdraw_reason_type, withdraw_free_text, ci_hash, created_at) VALUES
  ('olduser9', 'LOW_USAGE', '자주 안 쓰게 돼서요', 'hmac-ci-olduser9', '2026-10-10 09:00:00');

-- 소셜 로그인 계정 (1행)
INSERT INTO member_social_account (member_id, provider, provider_user_id, provider_email, refresh_token_enc) VALUES
  ('minseo22', 'KAKAO', 'kakao-3021458876', 'minseo22@example.com', 'ENC(AES256:kakao-refresh-token)');

-- 배송지 (3행)
INSERT INTO member_address (member_id, address_no, address_name, recipient_name, recipient_phone_enc, zipcode, address1, address2, is_default, delivery_request) VALUES
  ('jiwoo01', 1, '집', '김지우', 'ENC(AES256:jiwoo01-phone)', '04779', '서울 성동구 왕십리로 50', '101동 1203호', 'Y', '문 앞에 놓아 주세요'),
  ('jiwoo01', 2, '회사', '김지우', 'ENC(AES256:jiwoo01-phone)', '06236', '서울 강남구 테헤란로 152', '12층', 'N', '경비실에 맡겨 주세요'),
  ('minseo22', 1, '집', '이민서', 'ENC(AES256:minseo22-phone)', '13529', '경기 성남시 분당구 판교역로 166', 'B동 702호', 'Y', DEFAULT);

-- 스타일 (6행)
INSERT INTO style (style_code, style_name, image_url, sort_order, created_by) VALUES
  ('MINIMAL', '미니멀', 'https://cdn.example.com/style/minimal.jpg', 1, 'admin01'),
  ('CASUAL', '캐주얼', 'https://cdn.example.com/style/casual.jpg', 2, 'admin01'),
  ('CLASSIC', '클래식', 'https://cdn.example.com/style/classic.jpg', 3, 'admin01'),
  ('STREET', '스트릿', 'https://cdn.example.com/style/street.jpg', 4, 'admin01'),
  ('FEMININE', '페미닌', 'https://cdn.example.com/style/feminine.jpg', 5, 'admin01'),
  ('SPORTY', '스포티', 'https://cdn.example.com/style/sporty.jpg', 6, 'admin01');

-- 회원 선호 스타일 (3행)
INSERT INTO member_style (member_id, style_code) VALUES
  ('jiwoo01', 'MINIMAL'),
  ('jiwoo01', 'CLASSIC'),
  ('minseo22', 'CASUAL');

-- 회원 등급 혜택 (10행)
INSERT INTO member_grade_benefit (grade_code, benefit_no, benefit_type, title, description, sort_order, created_by) VALUES
  ('GREEN', 1, 'POINT', '구매 금액 0.5% 적립', DEFAULT, 1, 'admin01'),
  ('BLUE', 1, 'POINT', '구매 금액 1% 적립', DEFAULT, 1, 'admin01'),
  ('BLUE', 2, 'COUPON', '매월 3,000원 장바구니 쿠폰', '3만 원 이상 구매 시, 매월 1일 자동 발급', 2, 'admin01'),
  ('GOLD', 1, 'POINT', '구매 금액 1.5% 적립', DEFAULT, 1, 'admin01'),
  ('GOLD', 2, 'COUPON', '매월 10,000원 장바구니 쿠폰', DEFAULT, 2, 'admin01'),
  ('GOLD', 3, 'EXCHANGE', '월 1회 무료 교환', DEFAULT, 3, 'admin01'),
  ('BLACK', 1, 'POINT', '구매 금액 2% 적립', DEFAULT, 1, 'admin01'),
  ('BLACK', 2, 'COUPON', '매월 20,000원 장바구니 쿠폰', DEFAULT, 2, 'admin01'),
  ('BLACK', 3, 'EXCHANGE', '무료 교환 무제한', DEFAULT, 3, 'admin01'),
  ('BLACK', 4, 'CS', '전담 고객센터', DEFAULT, 4, 'admin01');

-- 회원 등급 이력 (4행)
INSERT INTO member_grade_history (member_id, history_no, prev_grade_code, grade_code, change_type, purchase_score, activity_score, total_score, score_from, score_to, applied_at) VALUES
  ('jiwoo01', 1, DEFAULT, 'GREEN', 'JOIN', DEFAULT, DEFAULT, DEFAULT, DEFAULT, DEFAULT, '2026-03-02 10:00:00'),
  ('jiwoo01', 2, 'GREEN', 'BLUE', 'MONTHLY', 236000, 14000, 250000, '2026-05-01', '2026-10-31', '2026-11-01 00:00:00'),
  ('minseo22', 1, DEFAULT, 'GREEN', 'JOIN', DEFAULT, DEFAULT, DEFAULT, DEFAULT, DEFAULT, '2026-06-15 21:10:00'),
  ('olduser9', 1, DEFAULT, 'GREEN', 'JOIN', DEFAULT, DEFAULT, DEFAULT, DEFAULT, DEFAULT, '2026-04-01 12:00:00');

-- 회원 상태 이력 (4행)
INSERT INTO member_status_history (member_id, history_no, prev_status, status, actor_type, reason, created_at) VALUES
  ('jiwoo01', 1, DEFAULT, 'ACTIVE', 'CUSTOMER', '회원 가입', '2026-03-02 10:00:00'),
  ('minseo22', 1, DEFAULT, 'ACTIVE', 'CUSTOMER', '회원 가입', '2026-06-15 21:10:00'),
  ('olduser9', 1, DEFAULT, 'ACTIVE', 'CUSTOMER', '회원 가입', '2026-04-01 12:00:00'),
  ('olduser9', 2, 'ACTIVE', 'WITHDRAWN', 'CUSTOMER', '회원 탈퇴', '2026-10-10 09:00:00');

-- 로그인 기록 (3행)
INSERT INTO member_login_history (member_id, login_no, login_method, login_result_type, login_channel, ip_address, user_agent, created_at) VALUES
  ('jiwoo01', 1, 'PASSWORD', 'WRONG_PASSWORD', 'PC_WEB', '203.0.113.10', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/131.0', '2026-11-30 09:11:30'),
  ('jiwoo01', 2, 'PASSWORD', 'SUCCESS', 'PC_WEB', '203.0.113.10', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/131.0', '2026-11-30 09:12:00'),
  ('minseo22', 1, 'KAKAO', 'SUCCESS', 'APP_IOS', '198.51.100.24', 'FashionMall/2.4 (iPhone; iOS 19.1)', '2026-11-29 22:40:00');

-- 회원 세션 (2행)
INSERT INTO member_session (member_id, session_no, refresh_token_hash, login_channel, device_name, ip_address, last_used_at, expires_at) VALUES
  ('jiwoo01', 1, 'sha256-refresh-jiwoo01-pc', 'PC_WEB', 'Windows Chrome', '203.0.113.10', '2026-11-30 09:12:00', '2026-12-30 09:12:00'),
  ('minseo22', 1, 'sha256-refresh-minseo22-ios', 'APP_IOS', 'iPhone', '198.51.100.24', '2026-11-29 22:40:00', '2026-12-29 22:40:00');

-- 회원 인증 토큰 (1행)
INSERT INTO member_token (member_id, token_no, token_type, token_hash, expires_at, used_at, created_at) VALUES
  ('jiwoo01', 1, 'EMAIL_VERIFY', 'sha256-token-jiwoo01-verify', '2026-03-03 10:00:00', '2026-03-02 10:05:00', '2026-03-02 10:00:00');

-- 비밀번호 이력 (1행)
INSERT INTO member_password_history (member_id, history_no, password_hash, created_at) VALUES
  ('jiwoo01', 1, '$2b$10$J1wooOldPasswordHashOnlyForSeedData000000000000000000', '2026-08-01 11:00:00');

-- 약관 (8행)
INSERT INTO terms (terms_type, version, terms_name, agree_point_type, is_required, terms_content, announced_at, effective_at, created_by) VALUES
  ('SERVICE', 1, '이용약관', 'JOIN', 'Y', '<h1>이용약관</h1><p>제1조(목적) ...</p>', '2026-02-20 10:00:00', '2026-03-01 00:00:00', 'admin01'),
  ('PRIVACY', 1, '개인정보 수집·이용 동의', 'JOIN', 'Y', '<h1>개인정보 수집·이용</h1><p>수집 항목: 이름, 휴대폰 번호 ...</p>', '2026-02-20 10:00:00', '2026-03-01 00:00:00', 'admin01'),
  ('AGE_14', 1, '만 14세 이상 확인', 'JOIN', 'Y', '<p>만 14세 이상입니다.</p>', DEFAULT, '2026-03-01 00:00:00', 'admin01'),
  ('MARKETING', 1, '마케팅 정보 수신 동의', 'JOIN', 'N', '<p>이벤트·혜택 정보를 문자·이메일·앱 푸시로 받습니다.</p>', DEFAULT, '2026-03-01 00:00:00', 'admin01'),
  ('SIZE_RECOMMEND', 1, '사이즈 정보 추천 동의', 'JOIN', 'N', '<p>키·몸무게·평소 사이즈로 사이즈를 추천합니다.</p>', DEFAULT, '2026-03-01 00:00:00', 'admin01'),
  ('ORDER_PURCHASE', 1, '구매 조건 확인 및 결제 진행 동의', 'ORDER', 'Y', '<p>주문 상품 정보와 결제 금액을 확인했습니다.</p>', DEFAULT, '2026-03-01 00:00:00', 'admin01'),
  ('ORDER_SELLER_PRIVACY', 1, '판매자 개인정보 제공 동의', 'ORDER', 'Y', '<p>제공받는 자: 주문 상품의 브랜드 ...</p>', DEFAULT, '2026-03-01 00:00:00', 'admin01'),
  ('ORDER_GUEST_PRIVACY', 1, '비회원 개인정보 수집 동의', 'GUEST_ORDER', 'Y', '<p>비회원 주문을 위해 이름·연락처를 수집합니다.</p>', DEFAULT, '2026-03-01 00:00:00', 'admin01');

-- 회원 약관 동의 (7행)
INSERT INTO member_terms_agreement (member_id, agreement_no, terms_type, version, is_agreed, ip_address, created_at) VALUES
  ('jiwoo01', 1, 'SERVICE', 1, 'Y', '203.0.113.10', '2026-03-02 10:00:00'),
  ('jiwoo01', 2, 'PRIVACY', 1, 'Y', '203.0.113.10', '2026-03-02 10:00:00'),
  ('jiwoo01', 3, 'AGE_14', 1, 'Y', '203.0.113.10', '2026-03-02 10:00:00'),
  ('jiwoo01', 4, 'MARKETING', 1, 'Y', '203.0.113.10', '2026-03-02 10:00:00'),
  ('minseo22', 1, 'SERVICE', 1, 'Y', '198.51.100.24', '2026-06-15 21:10:00'),
  ('minseo22', 2, 'PRIVACY', 1, 'Y', '198.51.100.24', '2026-06-15 21:10:00'),
  ('minseo22', 3, 'AGE_14', 1, 'Y', '198.51.100.24', '2026-06-15 21:10:00');

-- 회원 알림 설정 (2행)
INSERT INTO member_notification_setting (member_id, is_sms_marketing, is_email_marketing, is_push_marketing, is_night_push_marketing, marketing_agreed_at, is_like_alert) VALUES
  ('jiwoo01', 'Y', 'Y', 'Y', 'N', '2026-03-02 10:00:00', 'Y'),
  ('minseo22', 'N', 'N', 'N', 'N', DEFAULT, 'Y');

-- 브랜드 (3행)
INSERT INTO brand (brand_id, brand_name_ko, brand_name_en, brand_type, logo_url, description, status, created_by) VALUES
  ('atelier-noon', '아뜰리에 눈', 'ATELIER NOON', 'DESIGNER', 'https://cdn.example.com/brand/atelier-noon.png', '손바느질 마감의 울 코트와 니트를 만드는 디자이너 브랜드', 'ACTIVE', 'admin01'),
  ('mono-shoes', '모노 슈즈', 'MONO SHOES', 'DESIGNER', 'https://cdn.example.com/brand/mono-shoes.png', '군더더기 없는 가죽 스니커즈', 'ACTIVE', 'admin01'),
  ('haru-bag', '하루 백', 'HARU BAG', 'IMPORT', 'https://cdn.example.com/brand/haru-bag.png', '이탈리아 공방에서 만든 카프스킨 가방', 'ACTIVE', 'admin01');

-- 브랜드 배송 정책 (3행)
INSERT INTO brand_shipping_policy (brand_id, base_shipping_fee, free_shipping_min_amount, jeju_extra_fee, remote_extra_fee, return_shipping_fee, exchange_shipping_fee, return_zipcode, return_address1, return_address2, created_by) VALUES
  ('atelier-noon', 3000, 50000, 3000, 5000, 3000, 6000, '10881', '경기 파주시 회동길 100', '아뜰리에 눈 물류센터', 'an_admin'),
  ('mono-shoes', 3000, 100000, 3000, 5000, 3000, 6000, '17012', '경기 용인시 처인구 백옥대로 200', '모노 슈즈 물류', 'ms_admin'),
  ('haru-bag', 0, DEFAULT, 3000, 5000, 5000, 10000, '07299', '서울 영등포구 경인로 775', '하루 백 코리아 3층', 'hb_admin');

-- 추가 배송비 지역 우편번호 (4행)
INSERT INTO shipping_extra_zipcode (zipcode, area_type, area_name, created_by) VALUES
  ('63002', 'JEJU', '제주 제주시', 'admin01'),
  ('63534', 'JEJU', '제주 서귀포시', 'admin01'),
  ('23100', 'REMOTE', '인천 옹진군 덕적면', 'admin01'),
  ('40200', 'REMOTE', '경북 울릉군', 'admin01');

-- 카테고리 (11행)
INSERT INTO product_category (category_code, parent_code, category_name, depth, sort_order, item_type, default_notice_type, created_by) VALUES
  ('CLOTHING', DEFAULT, '의류', 1, 1, 'CLOTHING', 'CLOTHING', 'admin01'),
  ('OUTER', 'CLOTHING', '아우터', 2, 1, 'CLOTHING', 'CLOTHING', 'admin01'),
  ('COAT', 'OUTER', '코트', 3, 1, 'CLOTHING', 'CLOTHING', 'admin01'),
  ('TOP', 'CLOTHING', '상의', 2, 2, 'CLOTHING', 'CLOTHING', 'admin01'),
  ('KNIT', 'TOP', '니트', 3, 1, 'CLOTHING', 'CLOTHING', 'admin01'),
  ('SHOES', DEFAULT, '신발', 1, 2, 'SHOES', 'SHOES', 'admin01'),
  ('SNEAKERS', 'SHOES', '스니커즈', 2, 1, 'SHOES', 'SHOES', 'admin01'),
  ('LOW_SNEAKERS', 'SNEAKERS', '로우탑 스니커즈', 3, 1, 'SHOES', 'SHOES', 'admin01'),
  ('BAG', DEFAULT, '가방', 1, 3, 'BAG', 'BAG', 'admin01'),
  ('SHOULDER_BAG', 'BAG', '숄더백', 2, 1, 'BAG', 'BAG', 'admin01'),
  ('MINI_SHOULDER', 'SHOULDER_BAG', '미니 숄더백', 3, 1, 'BAG', 'BAG', 'admin01');

-- 상품 (4행)
INSERT INTO product (product_code, brand_id, category_code, style_no, gender, list_image_url, product_name, list_price, sale_price, is_exclusive, status, sale_started_at, created_by, created_at) VALUES
  ('1000123', 'atelier-noon', 'COAT', 'AN26FW-CT01', 'WOMEN', DEFAULT, '울 캐시미어 핸드메이드 코트', 498000, 398000, 'Y', 'ACTIVE', '2026-09-01 10:00:00', 'an_admin', '2026-08-25 15:00:00'),
  ('1000124', 'atelier-noon', 'KNIT', 'AN26FW-KN03', 'WOMEN', DEFAULT, '라운드넥 울 니트', 129000, 99000, 'N', 'ACTIVE', '2026-09-01 10:00:00', 'an_admin', '2026-08-25 15:10:00'),
  ('1000201', 'mono-shoes', 'LOW_SNEAKERS', 'MS-SN-001', 'UNISEX', DEFAULT, '레더 로우탑 스니커즈', 189000, 169000, 'N', 'ACTIVE', '2026-09-15 10:00:00', 'ms_admin', '2026-09-10 11:00:00'),
  ('1000301', 'haru-bag', 'MINI_SHOULDER', 'HB-MS-02', 'WOMEN', 'https://cdn.example.com/product/1000301/list.jpg', '카프스킨 미니 숄더백', 259000, 219000, 'N', 'ACTIVE', '2026-10-01 10:00:00', 'hb_admin', '2026-09-28 16:00:00');

-- 상품 상세 (4행)
INSERT INTO product_detail (product_code, detail_html) VALUES
  ('1000123', '<img src="https://cdn.example.com/product/1000123/detail-01.jpg"><p>울 90%, 캐시미어 10%. 모델 168cm, S 착용</p>'),
  ('1000124', '<img src="https://cdn.example.com/product/1000124/detail-01.jpg"><p>부드러운 메리노 울 니트</p>'),
  ('1000201', '<img src="https://cdn.example.com/product/1000201/detail-01.jpg"><p>정사이즈로 주문하세요</p>'),
  ('1000301', '<img src="https://cdn.example.com/product/1000301/detail-01.jpg"><p>이탈리아산 카프스킨</p>');

-- 상품 집계 (4행)
INSERT INTO product_stat (product_code, like_count, review_count, rating_sum, rating_avg, size_small_count, size_true_count, size_large_count) VALUES
  ('1000123', 2, 1, 5, 5, 0, 1, 0),
  ('1000124', 0, 0, 0, 0, DEFAULT, DEFAULT, DEFAULT),
  ('1000201', 0, 1, 4, 4, 1, 0, 0),
  ('1000301', 1, 0, 0, 0, DEFAULT, DEFAULT, DEFAULT);

-- 표준 색상 (6행)
INSERT INTO product_std_color (color_code, color_name, hex_code, sort_order, created_by) VALUES
  ('BLACK', '블랙', '#000000', 1, 'admin01'),
  ('WHITE', '화이트', '#FFFFFF', 2, 'admin01'),
  ('IVORY', '아이보리', '#F4EFE3', 3, 'admin01'),
  ('BEIGE', '베이지', '#D8C3A5', 4, 'admin01'),
  ('GRAY', '그레이', '#8C8C8C', 5, 'admin01'),
  ('NAVY', '네이비', '#1F2A44', 6, 'admin01');

-- 상품 컬러 (5행)
INSERT INTO product_color (product_code, color_no, brand_color_name, color_code, sort_order) VALUES
  ('1000123', 1, '블랙', 'BLACK', 1),
  ('1000123', 2, '크림 베이지', 'BEIGE', 2),
  ('1000124', 1, '아이보리', 'IVORY', 1),
  ('1000201', 1, '퓨어 화이트', 'WHITE', 1),
  ('1000301', 1, '블랙', 'BLACK', 1);

-- 상품 사이즈 (8행)
INSERT INTO product_size (product_code, size_no, size_label, sort_order) VALUES
  ('1000123', 1, 'S', 1),
  ('1000123', 2, 'M', 2),
  ('1000123', 3, 'L', 3),
  ('1000124', 1, 'FREE', 1),
  ('1000201', 1, '230', 1),
  ('1000201', 2, '240', 2),
  ('1000201', 3, '250', 3),
  ('1000301', 1, 'FREE', 1);

-- 상품 옵션 (11행)
INSERT INTO product_option (product_code, option_no, color_no, size_no) VALUES
  ('1000123', 1, 1, 1),
  ('1000123', 2, 1, 2),
  ('1000123', 3, 1, 3),
  ('1000123', 4, 2, 1),
  ('1000123', 5, 2, 2),
  ('1000123', 6, 2, 3),
  ('1000124', 1, 1, 1),
  ('1000201', 1, 1, 1),
  ('1000201', 2, 1, 2),
  ('1000201', 3, 1, 3),
  ('1000301', 1, 1, 1);

-- 상품 갤러리 이미지 (6행)
INSERT INTO product_image (product_code, image_no, color_no, image_type, image_url, sort_order) VALUES
  ('1000123', 1, DEFAULT, 'MAIN', 'https://cdn.example.com/product/1000123/main.jpg', 1),
  ('1000123', 2, 1, 'SUB', 'https://cdn.example.com/product/1000123/black-01.jpg', 2),
  ('1000123', 3, 2, 'SUB', 'https://cdn.example.com/product/1000123/beige-01.jpg', 3),
  ('1000124', 1, DEFAULT, 'MAIN', 'https://cdn.example.com/product/1000124/main.jpg', 1),
  ('1000201', 1, DEFAULT, 'MAIN', 'https://cdn.example.com/product/1000201/main.jpg', 1),
  ('1000301', 1, DEFAULT, 'MAIN', 'https://cdn.example.com/product/1000301/main.jpg', 1);

-- 표준 소재 (6행)
INSERT INTO product_std_material (material_code, material_name, sort_order, created_by) VALUES
  ('WOOL', '울', 1, 'admin01'),
  ('CASHMERE', '캐시미어', 2, 'admin01'),
  ('COTTON', '면', 3, 'admin01'),
  ('POLYESTER', '폴리에스터', 4, 'admin01'),
  ('COW_LEATHER', '소가죽', 5, 'admin01'),
  ('RUBBER', '고무', 6, 'admin01');

-- 상품 소재 (7행)
INSERT INTO product_material (product_code, part_type, material_code, ratio, sort_order) VALUES
  ('1000123', 'OUTER', 'WOOL', 90, 1),
  ('1000123', 'OUTER', 'CASHMERE', 10, 2),
  ('1000123', 'LINING', 'POLYESTER', 100, 3),
  ('1000124', 'OUTER', 'WOOL', 100, 1),
  ('1000201', 'UPPER', 'COW_LEATHER', DEFAULT, 1),
  ('1000201', 'SOLE', 'RUBBER', DEFAULT, 2),
  ('1000301', 'OUTER', 'COW_LEATHER', DEFAULT, 1);

-- 표준 세탁 기호 (41행)
INSERT INTO product_std_care (care_code, care_group_type, care_name, icon_url, sort_order, created_by) VALUES
  ('WASH_95', 'WASH', '95도 이하 물세탁', 'https://cdn.example.com/care/wash_95.svg', 1, 'admin01'),
  ('WASH_70', 'WASH', '70도 이하 물세탁', 'https://cdn.example.com/care/wash_70.svg', 2, 'admin01'),
  ('WASH_60', 'WASH', '60도 이하 물세탁', 'https://cdn.example.com/care/wash_60.svg', 3, 'admin01'),
  ('WASH_60_MILD', 'WASH', '60도 이하 약하게 물세탁', 'https://cdn.example.com/care/wash_60_mild.svg', 4, 'admin01'),
  ('WASH_40', 'WASH', '40도 이하 물세탁', 'https://cdn.example.com/care/wash_40.svg', 5, 'admin01'),
  ('WASH_40_MILD', 'WASH', '40도 이하 약하게 물세탁', 'https://cdn.example.com/care/wash_40_mild.svg', 6, 'admin01'),
  ('WASH_40_VERY_MILD', 'WASH', '40도 이하 매우 약하게 물세탁', 'https://cdn.example.com/care/wash_40_very_mild.svg', 7, 'admin01'),
  ('WASH_30', 'WASH', '30도 이하 물세탁', 'https://cdn.example.com/care/wash_30.svg', 8, 'admin01'),
  ('WASH_30_MILD', 'WASH', '30도 이하 약하게 물세탁', 'https://cdn.example.com/care/wash_30_mild.svg', 9, 'admin01'),
  ('WASH_30_VERY_MILD', 'WASH', '30도 이하 매우 약하게 물세탁', 'https://cdn.example.com/care/wash_30_very_mild.svg', 10, 'admin01'),
  ('WASH_HAND_40', 'WASH', '40도 이하 손세탁', 'https://cdn.example.com/care/wash_hand_40.svg', 11, 'admin01'),
  ('WASH_HAND_AMBIENT', 'WASH', '상온 손세탁', 'https://cdn.example.com/care/wash_hand_ambient.svg', 12, 'admin01'),
  ('WASH_NO', 'WASH', '물세탁 금지', 'https://cdn.example.com/care/wash_no.svg', 13, 'admin01'),
  ('BLEACH_ANY', 'BLEACH', '모든 표백제 사용 가능', 'https://cdn.example.com/care/bleach_any.svg', 1, 'admin01'),
  ('BLEACH_OXYGEN', 'BLEACH', '산소계 표백제만 사용', 'https://cdn.example.com/care/bleach_oxygen.svg', 2, 'admin01'),
  ('BLEACH_NO', 'BLEACH', '표백 금지', 'https://cdn.example.com/care/bleach_no.svg', 3, 'admin01'),
  ('TUMBLE_DRY_NORMAL', 'TUMBLE_DRY', '건조기 보통 온도', 'https://cdn.example.com/care/tumble_dry_normal.svg', 1, 'admin01'),
  ('TUMBLE_DRY_LOW', 'TUMBLE_DRY', '건조기 낮은 온도', 'https://cdn.example.com/care/tumble_dry_low.svg', 2, 'admin01'),
  ('TUMBLE_DRY_NO', 'TUMBLE_DRY', '건조기 금지', 'https://cdn.example.com/care/tumble_dry_no.svg', 3, 'admin01'),
  ('LINE_DRY', 'NATURAL_DRY', '옷걸이에 걸어 건조', 'https://cdn.example.com/care/line_dry.svg', 1, 'admin01'),
  ('LINE_DRY_SHADE', 'NATURAL_DRY', '그늘에 걸어 건조', 'https://cdn.example.com/care/line_dry_shade.svg', 2, 'admin01'),
  ('DRIP_LINE_DRY', 'NATURAL_DRY', '탈수 없이 걸어 건조', 'https://cdn.example.com/care/drip_line_dry.svg', 3, 'admin01'),
  ('DRIP_LINE_DRY_SHADE', 'NATURAL_DRY', '탈수 없이 그늘에 걸어 건조', 'https://cdn.example.com/care/drip_line_dry_shade.svg', 4, 'admin01'),
  ('FLAT_DRY', 'NATURAL_DRY', '뉘어서 건조', 'https://cdn.example.com/care/flat_dry.svg', 5, 'admin01'),
  ('FLAT_DRY_SHADE', 'NATURAL_DRY', '그늘에 뉘어서 건조', 'https://cdn.example.com/care/flat_dry_shade.svg', 6, 'admin01'),
  ('DRIP_FLAT_DRY', 'NATURAL_DRY', '탈수 없이 뉘어서 건조', 'https://cdn.example.com/care/drip_flat_dry.svg', 7, 'admin01'),
  ('DRIP_FLAT_DRY_SHADE', 'NATURAL_DRY', '탈수 없이 그늘에 뉘어서 건조', 'https://cdn.example.com/care/drip_flat_dry_shade.svg', 8, 'admin01'),
  ('IRON_HIGH', 'IRON', '210도 이하 다림질', 'https://cdn.example.com/care/iron_high.svg', 1, 'admin01'),
  ('IRON_MEDIUM', 'IRON', '160도 이하 다림질', 'https://cdn.example.com/care/iron_medium.svg', 2, 'admin01'),
  ('IRON_LOW', 'IRON', '120도 이하 다림질', 'https://cdn.example.com/care/iron_low.svg', 3, 'admin01'),
  ('IRON_LOW_NO_STEAM', 'IRON', '120도 이하 스팀 없이 다림질', 'https://cdn.example.com/care/iron_low_no_steam.svg', 4, 'admin01'),
  ('IRON_NO', 'IRON', '다림질 금지', 'https://cdn.example.com/care/iron_no.svg', 5, 'admin01'),
  ('DRYCLEAN_P', 'DRYCLEAN', '드라이클리닝(퍼클로로에틸렌·석유계)', 'https://cdn.example.com/care/dryclean_p.svg', 1, 'admin01'),
  ('DRYCLEAN_P_MILD', 'DRYCLEAN', '약하게 드라이클리닝(퍼클로로에틸렌·석유계)', 'https://cdn.example.com/care/dryclean_p_mild.svg', 2, 'admin01'),
  ('DRYCLEAN_F', 'DRYCLEAN', '석유계 드라이클리닝', 'https://cdn.example.com/care/dryclean_f.svg', 3, 'admin01'),
  ('DRYCLEAN_F_MILD', 'DRYCLEAN', '약하게 석유계 드라이클리닝', 'https://cdn.example.com/care/dryclean_f_mild.svg', 4, 'admin01'),
  ('DRYCLEAN_NO', 'DRYCLEAN', '드라이클리닝 금지', 'https://cdn.example.com/care/dryclean_no.svg', 5, 'admin01'),
  ('WETCLEAN_W', 'WETCLEAN', '웨트클리닝', 'https://cdn.example.com/care/wetclean_w.svg', 1, 'admin01'),
  ('WETCLEAN_W_MILD', 'WETCLEAN', '약하게 웨트클리닝', 'https://cdn.example.com/care/wetclean_w_mild.svg', 2, 'admin01'),
  ('WETCLEAN_W_VERY_MILD', 'WETCLEAN', '매우 약하게 웨트클리닝', 'https://cdn.example.com/care/wetclean_w_very_mild.svg', 3, 'admin01'),
  ('WETCLEAN_NO', 'WETCLEAN', '웨트클리닝 금지', 'https://cdn.example.com/care/wetclean_no.svg', 4, 'admin01');

-- 상품 세탁 방법 (11행)
INSERT INTO product_care (product_code, care_group_type, care_code) VALUES
  ('1000123', 'WASH', 'WASH_NO'),
  ('1000123', 'BLEACH', 'BLEACH_NO'),
  ('1000123', 'TUMBLE_DRY', 'TUMBLE_DRY_NO'),
  ('1000123', 'IRON', 'IRON_LOW'),
  ('1000123', 'DRYCLEAN', 'DRYCLEAN_P'),
  ('1000124', 'WASH', 'WASH_HAND_40'),
  ('1000124', 'BLEACH', 'BLEACH_NO'),
  ('1000124', 'TUMBLE_DRY', 'TUMBLE_DRY_NO'),
  ('1000124', 'NATURAL_DRY', 'FLAT_DRY_SHADE'),
  ('1000124', 'IRON', 'IRON_LOW'),
  ('1000124', 'DRYCLEAN', 'DRYCLEAN_P');

-- 실측 항목 (14행)
INSERT INTO product_measure_item (measure_item_code, measure_item_name, item_type, measure_guide, sort_order, created_by) VALUES
  ('TOTAL_LENGTH', '총장', 'CLOTHING', '뒷목 중심에서 밑단까지', 1, 'admin01'),
  ('SHOULDER', '어깨너비', 'CLOTHING', '어깨 끝점에서 반대쪽 끝점까지', 2, 'admin01'),
  ('CHEST', '가슴단면', 'CLOTHING', '겨드랑이 아래 좌우 끝까지', 3, 'admin01'),
  ('SLEEVE', '소매길이', 'CLOTHING', '어깨 끝점에서 소매 끝까지', 4, 'admin01'),
  ('WAIST', '허리단면', 'CLOTHING', DEFAULT, 5, 'admin01'),
  ('HIP', '엉덩이단면', 'CLOTHING', DEFAULT, 6, 'admin01'),
  ('THIGH', '허벅지단면', 'CLOTHING', DEFAULT, 7, 'admin01'),
  ('RISE', '밑위', 'CLOTHING', DEFAULT, 8, 'admin01'),
  ('HEM', '밑단단면', 'CLOTHING', DEFAULT, 9, 'admin01'),
  ('HEEL_HEIGHT', '굽 높이', 'SHOES', '뒤꿈치 바닥에서 굽 끝까지', 1, 'admin01'),
  ('BAG_WIDTH', '가로', 'BAG', DEFAULT, 1, 'admin01'),
  ('BAG_HEIGHT', '세로', 'BAG', DEFAULT, 2, 'admin01'),
  ('BAG_DEPTH', '폭', 'BAG', DEFAULT, 3, 'admin01'),
  ('STRAP_LENGTH', '끈 길이', 'BAG', '가장 길게 했을 때', 4, 'admin01');

-- 상품 실측 (23행)
INSERT INTO product_size_measure (product_code, size_no, measure_item_code, measure_value) VALUES
  ('1000123', 1, 'TOTAL_LENGTH', 110),
  ('1000123', 1, 'SHOULDER', 40),
  ('1000123', 1, 'CHEST', 52),
  ('1000123', 1, 'SLEEVE', 60),
  ('1000123', 2, 'TOTAL_LENGTH', 112),
  ('1000123', 2, 'SHOULDER', 42),
  ('1000123', 2, 'CHEST', 54),
  ('1000123', 2, 'SLEEVE', 61),
  ('1000123', 3, 'TOTAL_LENGTH', 114),
  ('1000123', 3, 'SHOULDER', 44),
  ('1000123', 3, 'CHEST', 56),
  ('1000123', 3, 'SLEEVE', 62),
  ('1000124', 1, 'TOTAL_LENGTH', 62),
  ('1000124', 1, 'SHOULDER', 48),
  ('1000124', 1, 'CHEST', 54),
  ('1000124', 1, 'SLEEVE', 58),
  ('1000201', 1, 'HEEL_HEIGHT', 3),
  ('1000201', 2, 'HEEL_HEIGHT', 3),
  ('1000201', 3, 'HEEL_HEIGHT', 3),
  ('1000301', 1, 'BAG_WIDTH', 22),
  ('1000301', 1, 'BAG_HEIGHT', 14),
  ('1000301', 1, 'BAG_DEPTH', 7),
  ('1000301', 1, 'STRAP_LENGTH', 120);

-- 카테고리 실측 항목 (13행)
INSERT INTO product_category_measure_item (category_code, measure_item_code, sort_order, created_by) VALUES
  ('OUTER', 'TOTAL_LENGTH', 1, 'admin01'),
  ('OUTER', 'SHOULDER', 2, 'admin01'),
  ('OUTER', 'CHEST', 3, 'admin01'),
  ('OUTER', 'SLEEVE', 4, 'admin01'),
  ('TOP', 'TOTAL_LENGTH', 1, 'admin01'),
  ('TOP', 'SHOULDER', 2, 'admin01'),
  ('TOP', 'CHEST', 3, 'admin01'),
  ('TOP', 'SLEEVE', 4, 'admin01'),
  ('SHOES', 'HEEL_HEIGHT', 1, 'admin01'),
  ('BAG', 'BAG_WIDTH', 1, 'admin01'),
  ('BAG', 'BAG_HEIGHT', 2, 'admin01'),
  ('BAG', 'BAG_DEPTH', 3, 'admin01'),
  ('BAG', 'STRAP_LENGTH', 4, 'admin01');

-- 상품 정보 고시 (4행)
INSERT INTO product_notice (product_code, notice_type, item_kind, material_text, color_text, size_text, manufacturer_name, importer_name, made_in, care_text, manufactured_ym, quality_warranty, as_manager_name, as_phone, created_by) VALUES
  ('1000123', 'CLOTHING', DEFAULT, '겉감: 울 90%, 캐시미어 10% / 안감: 폴리에스터 100%', '블랙, 크림 베이지', 'S, M, L (상세 사이즈 표 참고)', '아뜰리에 눈', DEFAULT, '대한민국', '드라이클리닝 전용. 물세탁·표백·건조기 금지, 120도 이하 다림질', '2026년 8월', '소비자분쟁해결기준(공정거래위원회 고시)에 따름', '아뜰리에 눈 고객센터', '02-1234-5678', 'an_admin'),
  ('1000124', 'CLOTHING', DEFAULT, '울 100%', '아이보리', 'FREE', '아뜰리에 눈', DEFAULT, '대한민국', '40도 이하 손세탁 또는 드라이클리닝, 그늘에 뉘어서 건조', '2026년 8월', '소비자분쟁해결기준(공정거래위원회 고시)에 따름', '아뜰리에 눈 고객센터', '02-1234-5678', 'an_admin'),
  ('1000201', 'SHOES', DEFAULT, '겉감: 소가죽 / 밑창: 고무', '퓨어 화이트', '230~250mm, 굽 높이 3cm', '모노 슈즈', DEFAULT, '대한민국', '가죽 전용 클리너 사용, 물에 담그지 마세요', DEFAULT, '소비자분쟁해결기준(공정거래위원회 고시)에 따름', '모노 슈즈 고객센터', '031-987-6543', 'ms_admin'),
  ('1000301', 'BAG', '숄더백', '카프스킨(소가죽)', '블랙', '가로 22 x 세로 14 x 폭 7cm', 'Haru Pelletteria', '하루 백 코리아', '이탈리아', '직사광선·습기를 피해 보관, 오염 시 마른 천으로 닦기', DEFAULT, '구입 후 1년 이내 제조 결함 무상 수선', '하루 백 코리아', '02-555-0101', 'hb_admin');

-- 옵션 재고 (11행)
INSERT INTO product_option_stock (product_code, option_no, stock_qty) VALUES
  ('1000123', 1, 10),
  ('1000123', 2, 9),
  ('1000123', 3, 10),
  ('1000123', 4, 10),
  ('1000123', 5, 10),
  ('1000123', 6, 10),
  ('1000124', 1, 20),
  ('1000201', 1, 14),
  ('1000201', 2, 14),
  ('1000201', 3, 15),
  ('1000301', 1, 5);

-- 주문 (3행)
INSERT INTO orders (order_no, order_sheet_key, member_id, guest_password_hash, order_type, order_channel, orderer_name, orderer_phone_enc, orderer_phone_hash, orderer_email, orderer_verified_at, product_amount, discount_amount, point_amount, shipping_fee, pay_amount, status, paid_at, created_at) VALUES
  ('20261120000001', '6f1c2a9e-3b7d-4c11-9a52-0d8e4f7b2c10', 'jiwoo01', DEFAULT, 'NORMAL', 'PC_WEB', '김지우', 'ENC(AES256:jiwoo01-phone)', 'hmac-phone-jiwoo01', 'jiwoo01@example.com', DEFAULT, 666000, 10000, 3000, 0, 653000, 'PAID', '2026-11-20 14:02:00', '2026-11-20 14:00:00'),
  ('20261125000001', 'a83d51f0-7e2c-4b9a-8d14-5c6f0e9b3a27', 'minseo22', DEFAULT, 'NORMAL', 'APP_IOS', '이민서', 'ENC(AES256:minseo22-phone)', 'hmac-phone-minseo22', 'minseo22@example.com', DEFAULT, 219000, 0, 0, 0, 219000, 'PAID', '2026-11-25 18:30:00', '2026-11-25 09:30:00'),
  ('20261128000001', 'd2e7b6c4-1f3a-4e58-b9c0-7a1d2e3f4b56', DEFAULT, '$2b$10$GuestOrderPasswordHashOnlyForSeedData000000000000000', 'NORMAL', 'MOBILE_WEB', '박도윤', 'ENC(AES256:guest-phone)', 'hmac-phone-guest-doyun', 'doyun@example.com', '2026-11-28 10:58:00', 169000, 0, 0, 0, 169000, 'PAID', '2026-11-28 11:03:00', '2026-11-28 11:00:00');

-- 주문 브랜드 (4행)
INSERT INTO order_brand (order_no, brand_id, product_amount, shipping_fee, extra_shipping_fee) VALUES
  ('20261120000001', 'atelier-noon', 497000, 0, 0),
  ('20261120000001', 'mono-shoes', 169000, 0, 0),
  ('20261125000001', 'haru-bag', 219000, 0, 0),
  ('20261128000001', 'mono-shoes', 169000, 0, 0);

-- 주문 상세 (5행)
INSERT INTO order_item (order_no, item_no, brand_id, product_code, option_no, product_name, brand_color_name, size_label, list_price, sale_price, extra_price, quantity, discount_amount, point_amount, earn_point, status, confirmed_at) VALUES
  ('20261120000001', 1, 'atelier-noon', '1000123', 2, '울 캐시미어 핸드메이드 코트', '블랙', 'M', 498000, 398000, 0, 1, 5977, 1794, 3902, 'CONFIRMED', '2026-11-30 09:20:00'),
  ('20261120000001', 2, 'atelier-noon', '1000124', 1, '라운드넥 울 니트', '아이보리', 'FREE', 129000, 99000, 0, 1, 1486, 445, 970, 'CANCELLED', DEFAULT),
  ('20261120000001', 3, 'mono-shoes', '1000201', 2, '레더 로우탑 스니커즈', '퓨어 화이트', '240', 189000, 169000, 0, 1, 2537, 761, 1657, 'CONFIRMED', '2026-11-30 09:20:00'),
  ('20261125000001', 1, 'haru-bag', '1000301', 1, '카프스킨 미니 숄더백', '블랙', 'FREE', 259000, 219000, 0, 1, 0, 0, 1095, 'RETURNED', DEFAULT),
  ('20261128000001', 1, 'mono-shoes', '1000201', 1, '레더 로우탑 스니커즈', '퓨어 화이트', '230', 189000, 169000, 0, 1, 0, 0, 0, 'PREPARING', DEFAULT);

-- 반품·교환 신청 (1행)
INSERT INTO delivery_claim (order_no, claim_no, brand_id, claim_type, claim_reason_type, claim_reason, fault_type, claim_shipping_fee, fee_pay_method, status, approved_at, collected_at, closed_at, created_by, created_at) VALUES
  ('20261125000001', 1, 'haru-bag', 'RETURN', 'CHANGE_MIND', '생각보다 크기가 작아요', 'CUSTOMER', 5000, 'REFUND_DEDUCT', 'COMPLETED', '2026-11-27 18:00:00', '2026-11-29 14:00:00', '2026-11-30 15:05:00', 'hb_admin', '2026-11-27 15:00:00');

-- 반품·교환 신청 상세 (1행)
INSERT INTO delivery_claim_item (order_no, claim_no, item_no, brand_id, quantity, accepted_quantity, restock_qty) VALUES
  ('20261125000001', 1, 1, 'haru-bag', 1, 1, 1);

-- 결제 (6행)
INSERT INTO payment (order_no, payment_no, tx_type, payment_type, orig_payment_no, pay_method, easy_pay_provider, pg_provider, pg_tx_id, amount, cancelled_amount, status, fail_reason, completed_at, failed_at, created_at) VALUES
  ('20261120000001', 1, 'PAY', 'ORDER', DEFAULT, 'CARD', DEFAULT, 'TOSS', 'tviva20261120140155a1b2', 653000, 97069, 'COMPLETED', DEFAULT, '2026-11-20 14:02:00', DEFAULT, '2026-11-20 14:00:30'),
  ('20261120000001', 2, 'CANCEL', 'ORDER', 1, 'CARD', DEFAULT, 'TOSS', 'tcan20261120201005c3d4', -97069, DEFAULT, 'COMPLETED', DEFAULT, '2026-11-20 20:10:05', DEFAULT, '2026-11-20 20:10:00'),
  ('20261125000001', 1, 'PAY', 'ORDER', DEFAULT, 'VIRTUAL_ACCOUNT', DEFAULT, 'TOSS', 'tviva20261125093100e5f6', 219000, 214000, 'COMPLETED', DEFAULT, '2026-11-25 18:30:00', DEFAULT, '2026-11-25 09:30:30'),
  ('20261125000001', 2, 'CANCEL', 'ORDER', 1, 'VIRTUAL_ACCOUNT', DEFAULT, 'TOSS', 'tcan20261130150500g7h8', -214000, DEFAULT, 'COMPLETED', DEFAULT, '2026-11-30 15:05:00', DEFAULT, '2026-11-30 15:00:00'),
  ('20261128000001', 1, 'PAY', 'ORDER', DEFAULT, 'EASY_PAY', 'KAKAOPAY', 'TOSS', DEFAULT, 169000, DEFAULT, 'FAILED', '사용자가 결제를 취소했습니다(PAY_PROCESS_CANCELED)', DEFAULT, '2026-11-28 11:01:10', '2026-11-28 11:00:30'),
  ('20261128000001', 2, 'PAY', 'ORDER', DEFAULT, 'EASY_PAY', 'KAKAOPAY', 'TOSS', 'tviva20261128110250i9j0', 169000, DEFAULT, 'COMPLETED', DEFAULT, '2026-11-28 11:03:00', DEFAULT, '2026-11-28 11:02:00');

-- 주문 취소 신청 (1행)
INSERT INTO order_cancel_request (order_no, cancel_request_no, brand_id, requester_type, cancel_reason_type, cancel_reason, is_approval_required, status, closed_at, created_at) VALUES
  ('20261120000001', 1, 'atelier-noon', 'CUSTOMER', 'CHANGE_MIND', '니트는 다른 색으로 다시 주문할게요', 'N', 'COMPLETED', '2026-11-20 20:10:00', '2026-11-20 20:09:00');

-- 결제 취소 정보 (2행)
INSERT INTO payment_cancel (order_no, payment_no, claim_no, cancel_request_no, cancel_reason_type, cancel_reason, refund_method, bank_code, account_no_enc, account_holder, holder_verified_at) VALUES
  ('20261120000001', 2, DEFAULT, 1, 'CHANGE_MIND', '니트는 다른 색으로 다시 주문할게요', 'PG_CANCEL', DEFAULT, DEFAULT, DEFAULT, DEFAULT),
  ('20261125000001', 2, 1, DEFAULT, 'RETURN', '생각보다 크기가 작아요', 'ACCOUNT_TRANSFER', '088', 'ENC(AES256:minseo22-account)', '이민서', '2026-11-27 10:00:00');

-- 결제 취소 상세 (2행)
INSERT INTO payment_cancel_item (order_no, payment_no, item_no, quantity, cancel_amount, point_refund_amount, shipping_refund_amount, shipping_deduct_amount, coupon_deduct_amount) VALUES
  ('20261120000001', 2, 2, 1, 97069, 445, 0, 0, 0),
  ('20261125000001', 2, 1, 1, 214000, 0, 0, 5000, 0);

-- 상품 재고 이력 (18행)
INSERT INTO product_stock_history (product_code, option_no, history_no, change_type, change_qty, after_stock_qty, order_no, item_no, claim_no, cancel_payment_no, actor_type, reason, created_by, created_at) VALUES
  ('1000123', 1, 1, 'INBOUND', 10, 10, DEFAULT, DEFAULT, DEFAULT, DEFAULT, 'BRAND', DEFAULT, 'an_admin', '2026-08-30 10:00:00'),
  ('1000123', 2, 1, 'INBOUND', 10, 10, DEFAULT, DEFAULT, DEFAULT, DEFAULT, 'BRAND', DEFAULT, 'an_admin', '2026-08-30 10:00:00'),
  ('1000123', 2, 2, 'ORDER', -1, 9, '20261120000001', 1, DEFAULT, DEFAULT, 'CUSTOMER', DEFAULT, DEFAULT, '2026-11-20 14:00:00'),
  ('1000123', 3, 1, 'INBOUND', 10, 10, DEFAULT, DEFAULT, DEFAULT, DEFAULT, 'BRAND', DEFAULT, 'an_admin', '2026-08-30 10:00:00'),
  ('1000123', 4, 1, 'INBOUND', 10, 10, DEFAULT, DEFAULT, DEFAULT, DEFAULT, 'BRAND', DEFAULT, 'an_admin', '2026-08-30 10:00:00'),
  ('1000123', 5, 1, 'INBOUND', 10, 10, DEFAULT, DEFAULT, DEFAULT, DEFAULT, 'BRAND', DEFAULT, 'an_admin', '2026-08-30 10:00:00'),
  ('1000123', 6, 1, 'INBOUND', 10, 10, DEFAULT, DEFAULT, DEFAULT, DEFAULT, 'BRAND', DEFAULT, 'an_admin', '2026-08-30 10:00:00'),
  ('1000124', 1, 1, 'INBOUND', 20, 20, DEFAULT, DEFAULT, DEFAULT, DEFAULT, 'BRAND', DEFAULT, 'an_admin', '2026-08-30 10:00:00'),
  ('1000124', 1, 2, 'ORDER', -1, 19, '20261120000001', 2, DEFAULT, DEFAULT, 'CUSTOMER', DEFAULT, DEFAULT, '2026-11-20 14:00:00'),
  ('1000124', 1, 3, 'ORDER_RESTORE', 1, 20, '20261120000001', 2, DEFAULT, 2, 'SYSTEM', '주문 취소 신청 1 취소 완료', DEFAULT, '2026-11-20 20:10:00'),
  ('1000201', 1, 1, 'INBOUND', 15, 15, DEFAULT, DEFAULT, DEFAULT, DEFAULT, 'BRAND', DEFAULT, 'ms_admin', '2026-09-14 10:00:00'),
  ('1000201', 1, 2, 'ORDER', -1, 14, '20261128000001', 1, DEFAULT, DEFAULT, 'CUSTOMER', DEFAULT, DEFAULT, '2026-11-28 11:00:00'),
  ('1000201', 2, 1, 'INBOUND', 15, 15, DEFAULT, DEFAULT, DEFAULT, DEFAULT, 'BRAND', DEFAULT, 'ms_admin', '2026-09-14 10:00:00'),
  ('1000201', 2, 2, 'ORDER', -1, 14, '20261120000001', 3, DEFAULT, DEFAULT, 'CUSTOMER', DEFAULT, DEFAULT, '2026-11-20 14:00:00'),
  ('1000201', 3, 1, 'INBOUND', 15, 15, DEFAULT, DEFAULT, DEFAULT, DEFAULT, 'BRAND', DEFAULT, 'ms_admin', '2026-09-14 10:00:00'),
  ('1000301', 1, 1, 'INBOUND', 5, 5, DEFAULT, DEFAULT, DEFAULT, DEFAULT, 'BRAND', DEFAULT, 'hb_admin', '2026-09-30 10:00:00'),
  ('1000301', 1, 2, 'ORDER', -1, 4, '20261125000001', 1, DEFAULT, DEFAULT, 'CUSTOMER', DEFAULT, DEFAULT, '2026-11-25 09:30:00'),
  ('1000301', 1, 3, 'CLAIM_RESTOCK', 1, 5, '20261125000001', 1, 1, DEFAULT, 'BRAND', '반품 검수 후 재입고', 'hb_admin', '2026-11-30 15:00:00');

-- 상품 찜 (3행)
INSERT INTO product_like (member_id, product_code, liked_price, created_at) VALUES
  ('jiwoo01', '1000123', 398000, '2026-11-10 21:00:00'),
  ('minseo22', '1000123', 398000, '2026-11-18 23:10:00'),
  ('minseo22', '1000301', 239000, '2026-10-20 22:00:00');

-- 장바구니 상품 (1행)
INSERT INTO cart_item (member_id, product_code, option_no, quantity, created_at) VALUES
  ('minseo22', '1000123', 4, 1, '2026-11-29 22:45:00');

-- 주문 배송지 (3행)
INSERT INTO order_delivery (order_no, recipient_name, recipient_phone_enc, zipcode, address1, address2, delivery_request) VALUES
  ('20261120000001', '김지우', 'ENC(AES256:jiwoo01-phone)', '04779', '서울 성동구 왕십리로 50', '101동 1203호', '문 앞에 놓아 주세요'),
  ('20261125000001', '이민서', 'ENC(AES256:minseo22-phone)', '13529', '경기 성남시 분당구 판교역로 166', 'B동 702호', DEFAULT),
  ('20261128000001', '박도윤', 'ENC(AES256:guest-phone)', '48058', '부산 해운대구 센텀중앙로 79', '1502호', '배송 전 연락 주세요');

-- 주문 배송지 변경 이력 (1행)
INSERT INTO order_delivery_history (order_no, history_no, recipient_name, recipient_phone_enc, zipcode, address1, address2, delivery_request, actor_type, reason, created_at) VALUES
  ('20261120000001', 1, '김지우', 'ENC(AES256:jiwoo01-phone)', '06236', '서울 강남구 테헤란로 152', '12층', '경비실에 맡겨 주세요', 'CUSTOMER', '회사 대신 집으로 받기', '2026-11-20 16:00:00');

-- 주문 상세 상태 이력 (19행)
INSERT INTO order_item_history (order_no, item_no, history_no, prev_status, status, actor_type, reason, created_by, created_at) VALUES
  ('20261120000001', 1, 1, DEFAULT, 'ORDERED', 'CUSTOMER', DEFAULT, DEFAULT, '2026-11-20 14:02:00'),
  ('20261120000001', 1, 2, 'ORDERED', 'PREPARING', 'BRAND', DEFAULT, 'an_admin', '2026-11-21 09:00:00'),
  ('20261120000001', 1, 3, 'PREPARING', 'SHIPPING', 'SYSTEM', DEFAULT, DEFAULT, '2026-11-21 17:00:00'),
  ('20261120000001', 1, 4, 'SHIPPING', 'DELIVERED', 'SYSTEM', DEFAULT, DEFAULT, '2026-11-23 13:40:00'),
  ('20261120000001', 1, 5, 'DELIVERED', 'CONFIRMED', 'CUSTOMER', DEFAULT, DEFAULT, '2026-11-30 09:20:00'),
  ('20261120000001', 2, 1, DEFAULT, 'ORDERED', 'CUSTOMER', DEFAULT, DEFAULT, '2026-11-20 14:02:00'),
  ('20261120000001', 2, 2, 'ORDERED', 'CANCELLED', 'CUSTOMER', '주문 취소 신청 1 취소 완료', DEFAULT, '2026-11-20 20:10:00'),
  ('20261120000001', 3, 1, DEFAULT, 'ORDERED', 'CUSTOMER', DEFAULT, DEFAULT, '2026-11-20 14:02:00'),
  ('20261120000001', 3, 2, 'ORDERED', 'PREPARING', 'BRAND', DEFAULT, 'ms_admin', '2026-11-21 10:00:00'),
  ('20261120000001', 3, 3, 'PREPARING', 'SHIPPING', 'SYSTEM', DEFAULT, DEFAULT, '2026-11-21 18:00:00'),
  ('20261120000001', 3, 4, 'SHIPPING', 'DELIVERED', 'SYSTEM', DEFAULT, DEFAULT, '2026-11-22 15:10:00'),
  ('20261120000001', 3, 5, 'DELIVERED', 'CONFIRMED', 'CUSTOMER', DEFAULT, DEFAULT, '2026-11-30 09:20:00'),
  ('20261125000001', 1, 1, DEFAULT, 'ORDERED', 'SYSTEM', '가상계좌 입금 확인', DEFAULT, '2026-11-25 18:30:00'),
  ('20261125000001', 1, 2, 'ORDERED', 'PREPARING', 'BRAND', DEFAULT, 'hb_admin', '2026-11-26 09:00:00'),
  ('20261125000001', 1, 3, 'PREPARING', 'SHIPPING', 'SYSTEM', DEFAULT, DEFAULT, '2026-11-26 16:00:00'),
  ('20261125000001', 1, 4, 'SHIPPING', 'DELIVERED', 'SYSTEM', DEFAULT, DEFAULT, '2026-11-27 12:00:00'),
  ('20261125000001', 1, 5, 'DELIVERED', 'RETURNED', 'SYSTEM', '반품·교환 신청 1 반품 완료', DEFAULT, '2026-11-30 15:10:00'),
  ('20261128000001', 1, 1, DEFAULT, 'ORDERED', 'CUSTOMER', DEFAULT, DEFAULT, '2026-11-28 11:03:00'),
  ('20261128000001', 1, 2, 'ORDERED', 'PREPARING', 'BRAND', DEFAULT, 'ms_admin', '2026-11-29 10:00:00');

-- 주문 번호 채번 (3행)
INSERT INTO order_no_counter (counter_date, last_no) VALUES
  ('2026-11-20', 1),
  ('2026-11-25', 1),
  ('2026-11-28', 1);

-- 주문 약관 동의 (7행)
INSERT INTO order_terms_agreement (order_no, terms_type, version, ip_address) VALUES
  ('20261120000001', 'ORDER_PURCHASE', 1, '203.0.113.10'),
  ('20261120000001', 'ORDER_SELLER_PRIVACY', 1, '203.0.113.10'),
  ('20261125000001', 'ORDER_PURCHASE', 1, '198.51.100.24'),
  ('20261125000001', 'ORDER_SELLER_PRIVACY', 1, '198.51.100.24'),
  ('20261128000001', 'ORDER_PURCHASE', 1, '192.0.2.77'),
  ('20261128000001', 'ORDER_SELLER_PRIVACY', 1, '192.0.2.77'),
  ('20261128000001', 'ORDER_GUEST_PRIVACY', 1, '192.0.2.77');

-- 주문 취소 신청 상세 (1행)
INSERT INTO order_cancel_request_item (order_no, cancel_request_no, item_no, brand_id, quantity) VALUES
  ('20261120000001', 1, 2, 'atelier-noon', 1);

-- 주문 취소 처리 이력 (4행)
INSERT INTO order_cancel_request_history (order_no, cancel_request_no, history_no, action_type, prev_status, status, actor_type, reason, cancel_payment_no, created_at) VALUES
  ('20261120000001', 1, 1, 'REQUEST', DEFAULT, 'REQUESTED', 'CUSTOMER', DEFAULT, DEFAULT, '2026-11-20 20:09:00'),
  ('20261120000001', 1, 2, 'COMPLETE', 'REQUESTED', 'COMPLETED', 'SYSTEM', '주문 접수 상품만이라 바로 취소 완료', DEFAULT, '2026-11-20 20:10:00'),
  ('20261120000001', 1, 3, 'REFUND_COMPLETE', 'COMPLETED', 'COMPLETED', 'SYSTEM', DEFAULT, 2, '2026-11-20 20:10:05'),
  ('20261120000001', 1, 4, 'STOCK_RESTORE', 'COMPLETED', 'COMPLETED', 'SYSTEM', DEFAULT, 2, '2026-11-20 20:10:05');

-- 결제 카드 정보 (1행)
INSERT INTO payment_card (order_no, payment_no, card_company_code, card_no_masked, installment_months, approval_no) VALUES
  ('20261120000001', 1, 'SHINHAN', '5409-12**-****-3456', 3, '30012345');

-- 결제 가상계좌 정보 (1행)
INSERT INTO payment_vaccount (order_no, payment_no, bank_code, vaccount_no, deposit_due_at) VALUES
  ('20261125000001', 1, '004', '27990204123456', '2026-11-28 23:59:59');

-- 현금영수증 (2행)
INSERT INTO payment_cash_receipt (order_no, receipt_no, payment_no, cancel_payment_no, issue_type, usage_type, id_no_type, id_no_enc, receipt_amount, supply_amount, vat_amount, status, pg_receipt_key, nts_approval_no, receipt_url, issued_at) VALUES
  ('20261125000001', 1, 1, DEFAULT, 'ISSUE', 'INCOME_DEDUCTION', 'PHONE', 'ENC(AES256:minseo22-phone)', 219000, 199091, 19909, 'ISSUED', 'rcpt20261125183100a', 'N2611250001', 'https://receipt.example.com/r/20261125183100a', '2026-11-25 18:31:00'),
  ('20261125000001', 2, 1, 2, 'CANCEL', 'INCOME_DEDUCTION', 'PHONE', 'ENC(AES256:minseo22-phone)', 214000, 194545, 19455, 'ISSUED', 'rcpt20261130150600b', 'N2611300002', 'https://receipt.example.com/r/20261130150600b', '2026-11-30 15:06:00');

-- 택배사 (5행)
INSERT INTO delivery_carrier (carrier_code, carrier_name, tracking_url, sort_order, created_by) VALUES
  ('CJ', 'CJ대한통운', 'https://tracker.example.com/cj?invoice={invoice_no}', 1, 'admin01'),
  ('HANJIN', '한진택배', 'https://tracker.example.com/hanjin?invoice={invoice_no}', 2, 'admin01'),
  ('LOTTE', '롯데택배', 'https://tracker.example.com/lotte?invoice={invoice_no}', 3, 'admin01'),
  ('POST', '우체국택배', 'https://tracker.example.com/post?invoice={invoice_no}', 4, 'admin01'),
  ('LOGEN', '로젠택배', 'https://tracker.example.com/logen?invoice={invoice_no}', 5, 'admin01');

-- 출고 (4행)
INSERT INTO delivery_shipment (order_no, shipment_no, brand_id, status, carrier_code, invoice_no, planned_ship_date, invoiced_at, shipped_at, delivered_at, created_by, created_at) VALUES
  ('20261120000001', 1, 'atelier-noon', 'DELIVERED', 'CJ', '612345678901', DEFAULT, '2026-11-21 11:00:00', '2026-11-21 17:00:00', '2026-11-23 13:40:00', 'an_admin', '2026-11-21 09:00:00'),
  ('20261120000001', 2, 'mono-shoes', 'DELIVERED', 'HANJIN', '520987654321', DEFAULT, '2026-11-21 12:00:00', '2026-11-21 18:00:00', '2026-11-22 15:10:00', 'ms_admin', '2026-11-21 10:00:00'),
  ('20261125000001', 1, 'haru-bag', 'DELIVERED', 'LOTTE', '409876543210', DEFAULT, '2026-11-26 13:00:00', '2026-11-26 16:00:00', '2026-11-27 12:00:00', 'hb_admin', '2026-11-26 09:00:00'),
  ('20261128000001', 1, 'mono-shoes', 'READY', DEFAULT, DEFAULT, '2026-12-02', DEFAULT, DEFAULT, DEFAULT, 'ms_admin', '2026-11-29 10:00:00');

-- 출고 상세 (4행)
INSERT INTO delivery_shipment_item (order_no, item_no, shipment_no, brand_id, quantity) VALUES
  ('20261120000001', 1, 1, 'atelier-noon', 1),
  ('20261120000001', 3, 2, 'mono-shoes', 1),
  ('20261125000001', 1, 1, 'haru-bag', 1),
  ('20261128000001', 1, 1, 'mono-shoes', 1);

-- 배송 추적 이력 (8행)
INSERT INTO delivery_tracking (order_no, shipment_no, tracking_no, event_type, event_location, event_message, event_at) VALUES
  ('20261120000001', 1, 1, 'PICKED_UP', '파주 집배점', '상품을 인수했습니다', '2026-11-21 17:00:00'),
  ('20261120000001', 1, 2, 'IN_TRANSIT', '곤지암 Hub', '간선 상차', '2026-11-22 02:10:00'),
  ('20261120000001', 1, 3, 'OUT_FOR_DELIVERY', '성동 집배점', '배송 출발', '2026-11-23 08:30:00'),
  ('20261120000001', 1, 4, 'DELIVERED', '성동 집배점', '문 앞 배송 완료', '2026-11-23 13:40:00'),
  ('20261120000001', 2, 1, 'PICKED_UP', '용인 집배점', DEFAULT, '2026-11-21 18:00:00'),
  ('20261120000001', 2, 2, 'DELIVERED', '성동 집배점', '배송 완료', '2026-11-22 15:10:00'),
  ('20261125000001', 1, 1, 'PICKED_UP', '영등포 집배점', DEFAULT, '2026-11-26 16:00:00'),
  ('20261125000001', 1, 2, 'DELIVERED', '분당 집배점', '배송 완료', '2026-11-27 12:00:00');

-- 반품·교환 회수 정보 (1행)
INSERT INTO delivery_claim_pickup (order_no, claim_no, pickup_method, pickup_name, pickup_phone_enc, pickup_zipcode, pickup_address1, pickup_address2, carrier_code, invoice_no) VALUES
  ('20261125000001', 1, 'PICKUP', '이민서', 'ENC(AES256:minseo22-phone)', '13529', '경기 성남시 분당구 판교역로 166', 'B동 702호', 'LOTTE', '409912345678');

-- 반품·교환 처리 이력 (4행)
INSERT INTO delivery_claim_history (order_no, claim_no, history_no, prev_status, status, actor_type, reason, created_by, created_at) VALUES
  ('20261125000001', 1, 1, DEFAULT, 'REQUESTED', 'CUSTOMER', DEFAULT, DEFAULT, '2026-11-27 15:00:00'),
  ('20261125000001', 1, 2, 'REQUESTED', 'COLLECTING', 'BRAND', '반품 승인, 회수 요청', 'hb_admin', '2026-11-27 18:00:00'),
  ('20261125000001', 1, 3, 'COLLECTING', 'COLLECTED', 'SYSTEM', '회수 송장 배송 완료', DEFAULT, '2026-11-29 14:00:00'),
  ('20261125000001', 1, 4, 'COLLECTED', 'COMPLETED', 'SYSTEM', '검수 후 계좌 환불 완료', DEFAULT, '2026-11-30 15:05:00');

-- 쿠폰 (3행)
INSERT INTO coupon (coupon_code, brand_id, coupon_name, coupon_type, discount_type, discount_value, max_discount_amount, min_order_amount, burden_type, brand_burden_rate, issue_type, auto_issue_type, grade_code, issue_limit_count, issued_count, per_member_limit, issue_start_at, issue_end_at, valid_days, valid_end_at, status, created_by) VALUES
  ('CP2026110001', DEFAULT, '11월 장바구니 10,000원 할인', 'CART', 'AMOUNT', 10000, DEFAULT, 100000, 'PLATFORM', 0, 'DOWNLOAD', DEFAULT, DEFAULT, 1000, 1, 1, '2026-11-01 00:00:00', '2026-11-30 23:59:59', DEFAULT, '2026-12-07 23:59:59', 'ACTIVE', 'admin01'),
  ('CP2026110002', 'haru-bag', '하루 백 가방 10% 할인', 'PRODUCT', 'RATE', 10, 30000, 0, 'BRAND', 100, 'DOWNLOAD', DEFAULT, DEFAULT, DEFAULT, 0, 1, '2026-11-15 00:00:00', '2026-12-15 23:59:59', 14, DEFAULT, 'ACTIVE', 'hb_admin'),
  ('CP2026110003', DEFAULT, 'BLUE 등급 3,000원 쿠폰', 'CART', 'AMOUNT', 3000, DEFAULT, 30000, 'PLATFORM', 0, 'AUTO', 'GRADE', 'BLUE', DEFAULT, 1, 1, '2026-11-01 00:00:00', DEFAULT, 30, DEFAULT, 'ACTIVE', 'admin01');

-- 쿠폰 적용 대상 (1행)
INSERT INTO coupon_target (coupon_code, target_no, category_code, is_excluded) VALUES
  ('CP2026110002', 1, 'BAG', 'N');

-- 회원 쿠폰 (2행)
INSERT INTO member_coupon (member_id, member_coupon_no, coupon_code, expires_at, status, used_at, created_at) VALUES
  ('jiwoo01', 1, 'CP2026110001', '2026-12-07 23:59:59', 'USED', '2026-11-20 14:00:00', '2026-11-18 20:00:00'),
  ('jiwoo01', 2, 'CP2026110003', '2026-12-01 00:00:00', 'ACTIVE', DEFAULT, '2026-11-01 00:00:00');

-- 주문 쿠폰 사용 (1행)
INSERT INTO order_coupon (order_no, use_no, member_id, member_coupon_no, discount_amount, brand_burden_amount, created_at) VALUES
  ('20261120000001', 1, 'jiwoo01', 1, 10000, 0, '2026-11-20 14:00:00');

-- 주문 상세 쿠폰 배분 (3행)
INSERT INTO order_item_coupon (order_no, item_no, use_no, discount_amount, brand_burden_amount) VALUES
  ('20261120000001', 1, 1, 5977, 0),
  ('20261120000001', 2, 1, 1486, 0),
  ('20261120000001', 3, 1, 2537, 0);

-- 회원 포인트 (2행)
INSERT INTO member_point (member_id, point_balance) VALUES
  ('jiwoo01', 13004),
  ('minseo22', 0);

-- 포인트 내역 (5행)
INSERT INTO member_point_history (member_id, history_no, change_type, change_point, after_point_balance, remaining_point, expires_at, order_no, item_no, reason, created_by, created_at) VALUES
  ('jiwoo01', 1, 'EARN_EVENT', 10000, 10000, 7445, '2027-10-01 00:00:00', DEFAULT, DEFAULT, '가을 첫 구매 이벤트', 'admin01', '2026-10-01 10:00:00'),
  ('jiwoo01', 2, 'USE', -3000, 7000, DEFAULT, DEFAULT, '20261120000001', DEFAULT, DEFAULT, DEFAULT, '2026-11-20 14:00:00'),
  ('jiwoo01', 3, 'USE_CANCEL', 445, 7445, DEFAULT, DEFAULT, '20261120000001', 2, '니트 부분 취소 포인트 환원', DEFAULT, '2026-11-20 20:10:05'),
  ('jiwoo01', 4, 'EARN_ORDER', 3902, 11347, 3902, '2027-11-30 09:20:00', '20261120000001', 1, DEFAULT, DEFAULT, '2026-11-30 09:20:00'),
  ('jiwoo01', 5, 'EARN_ORDER', 1657, 13004, 1657, '2027-11-30 09:20:00', '20261120000001', 3, DEFAULT, DEFAULT, '2026-11-30 09:20:00');

-- 상품 리뷰 (2행)
INSERT INTO product_review (order_no, item_no, member_id, product_code, rating, content, size_fit_type, width_fit_type, height_cm, weight_kg, top_size, bottom_size, shoe_size_mm, is_body_public, is_photo_review, helpful_count, status, created_at) VALUES
  ('20261120000001', 1, 'jiwoo01', '1000123', 5, '어깨선이 예쁘게 떨어지고 생각보다 가벼워요. 평소 S인데 M도 여유 있게 맞아요.', 'TRUE_TO_SIZE', DEFAULT, 165, 52, 'S', '26', DEFAULT, 'Y', 'Y', 1, 'ACTIVE', '2026-11-30 10:00:00'),
  ('20261120000001', 3, 'jiwoo01', '1000201', 4, '가죽이 부드러운데 반 치수 작게 나왔어요.', 'SMALL', 'NORMAL', DEFAULT, DEFAULT, DEFAULT, DEFAULT, 240, 'N', 'N', 0, 'ACTIVE', '2026-11-30 10:05:00');

-- 리뷰 사진 (1행)
INSERT INTO product_review_image (order_no, item_no, image_no, image_url, sort_order) VALUES
  ('20261120000001', 1, 1, 'https://cdn.example.com/review/20261120000001-1-1.jpg', 1);

-- 리뷰 브랜드 답글 (1행)
INSERT INTO product_review_reply (order_no, item_no, reply_content, created_by, created_at) VALUES
  ('20261120000001', 1, '따뜻한 후기 감사합니다. 겨울 내내 잘 입어 주세요!', 'an_admin', '2026-11-30 14:00:00');

-- 리뷰 도움돼요 (1행)
INSERT INTO product_review_helpful (order_no, item_no, member_id, created_at) VALUES
  ('20261120000001', 1, 'minseo22', '2026-11-30 21:00:00');

-- 공통 코드 그룹 (66행)
INSERT INTO common_code_group (group_code, group_name, description, is_active) VALUES
  ('JOIN_METHOD', '회원 가입 수단', 'member_account.join_method', 'Y'),
  ('CHANNEL', '접속 경로', 'member_account.join_channel, member_login_history.login_channel, member_session.login_channel, orders.order_channel', 'Y'),
  ('MEMBER_STATUS', '회원 상태', 'member_account.status, member_status_history.prev_status, member_status_history.status', 'Y'),
  ('MEMBER_GENDER', '회원 성별', 'member_account.gender', 'Y'),
  ('TOP_SIZE', '회원 평소 상의 사이즈', 'member_body.top_size, product_review.top_size', 'Y'),
  ('WITHDRAW_REASON_TYPE', '탈퇴 사유 유형', 'member_withdrawal.withdraw_reason_type', 'Y'),
  ('PROVIDER', '소셜 제공자', 'member_social_account.provider', 'Y'),
  ('BENEFIT_TYPE', '등급 혜택 유형', 'member_grade_benefit.benefit_type', 'Y'),
  ('GRADE_CHANGE_TYPE', '등급 변경 유형', 'member_grade_history.change_type', 'Y'),
  ('ACTOR_TYPE', '처리 주체 유형', 'member_status_history.actor_type, product_stock_history.actor_type, order_delivery_history.actor_type, order_item_history.actor_type, order_cancel_request_history.actor_type, delivery_claim_history.ac', 'Y'),
  ('LOGIN_METHOD', '로그인 수단', 'member_login_history.login_method', 'Y'),
  ('LOGIN_RESULT_TYPE', '로그인 결과 유형', 'member_login_history.login_result_type', 'Y'),
  ('TOKEN_TYPE', '토큰 유형', 'member_token.token_type', 'Y'),
  ('TERMS_TYPE', '약관 유형', 'terms.terms_type, member_terms_agreement.terms_type, order_terms_agreement.terms_type', 'Y'),
  ('AGREE_POINT_TYPE', '동의 시점 유형', 'terms.agree_point_type', 'Y'),
  ('BRAND_TYPE', '브랜드 유형', 'brand.brand_type', 'Y'),
  ('BRAND_STATUS', '브랜드 상태', 'brand.status', 'Y'),
  ('AREA_TYPE', '지역 유형', 'shipping_extra_zipcode.area_type', 'Y'),
  ('PRODUCT_GENDER', '상품 성별', 'product.gender', 'Y'),
  ('PRODUCT_STATUS', '상품 상태', 'product.status', 'Y'),
  ('PRODUCT_OPTION_STATUS', '옵션 상태', 'product_option.status', 'Y'),
  ('IMAGE_TYPE', '이미지 유형', 'product_image.image_type', 'Y'),
  ('PART_TYPE', '부위 유형', 'product_material.part_type', 'Y'),
  ('CARE_GROUP_TYPE', '세탁 분류 유형', 'product_care.care_group_type, product_std_care.care_group_type', 'Y'),
  ('ITEM_TYPE', '품목 유형', 'product_category.item_type, product_measure_item.item_type', 'Y'),
  ('NOTICE_TYPE', '고시 유형', 'product_category.default_notice_type, product_notice.notice_type', 'Y'),
  ('STOCK_CHANGE_TYPE', '재고 변경 유형', 'product_stock_history.change_type', 'Y'),
  ('ORDER_TYPE', '주문 유형', 'orders.order_type', 'Y'),
  ('ORDER_STATUS', '주문 상태', 'orders.status', 'Y'),
  ('ORDER_ITEM_STATUS', '주문 상세 상태', 'order_item.status, order_item_history.prev_status, order_item_history.status', 'Y'),
  ('REQUESTER_TYPE', '신청 주체 유형', 'order_cancel_request.requester_type', 'Y'),
  ('CANCEL_REASON_TYPE', '취소 사유 유형', 'order_cancel_request.cancel_reason_type, payment_cancel.cancel_reason_type', 'Y'),
  ('CANCEL_REQUEST_STATUS', '주문 취소 신청 상태', 'order_cancel_request.status, order_cancel_request_history.prev_status, order_cancel_request_history.status', 'Y'),
  ('CANCEL_ACTION_TYPE', '주문 취소 처리 유형', 'order_cancel_request_history.action_type', 'Y'),
  ('TX_TYPE', '거래 유형', 'payment.tx_type', 'Y'),
  ('PAYMENT_TYPE', '결제 유형', 'payment.payment_type', 'Y'),
  ('PAY_METHOD', '결제 수단', 'payment.pay_method', 'Y'),
  ('EASY_PAY_PROVIDER', '간편결제 종류', 'payment.easy_pay_provider', 'Y'),
  ('PG_PROVIDER', 'PG사', 'payment.pg_provider', 'Y'),
  ('PAYMENT_STATUS', '결제 상태', 'payment.status', 'Y'),
  ('BANK_CODE', '은행', 'member_refund_account.bank_code, payment.bank_code, payment_vaccount.bank_code, payment_cancel.bank_code', 'Y'),
  ('CARD_COMPANY_CODE', '카드사', 'payment_card.card_company_code', 'Y'),
  ('REFUND_METHOD', '환불 방법', 'payment_cancel.refund_method', 'Y'),
  ('RECEIPT_ISSUE_TYPE', '현금영수증 발급 유형', 'payment_cash_receipt.issue_type', 'Y'),
  ('USAGE_TYPE', '현금영수증 용도 유형', 'payment_cash_receipt.usage_type', 'Y'),
  ('ID_NO_TYPE', '현금영수증 발급 번호 유형', 'payment_cash_receipt.id_no_type', 'Y'),
  ('RECEIPT_STATUS', '현금영수증 상태', 'payment_cash_receipt.status', 'Y'),
  ('SHIPMENT_STATUS', '출고 상태', 'delivery_shipment.status', 'Y'),
  ('EVENT_TYPE', '추적 이벤트 유형', 'delivery_tracking.event_type', 'Y'),
  ('CLAIM_TYPE', '반품·교환 신청 유형', 'delivery_claim.claim_type', 'Y'),
  ('CLAIM_REASON_TYPE', '반품·교환 신청 사유 유형', 'delivery_claim.claim_reason_type', 'Y'),
  ('FAULT_TYPE', '귀책 유형', 'delivery_claim.fault_type', 'Y'),
  ('FEE_PAY_METHOD', '배송비 결제 방식', 'delivery_claim.fee_pay_method', 'Y'),
  ('CLAIM_STATUS', '반품·교환 신청 상태', 'delivery_claim.status, delivery_claim_history.prev_status, delivery_claim_history.status', 'Y'),
  ('PICKUP_METHOD', '회수 방법', 'delivery_claim_pickup.pickup_method', 'Y'),
  ('COUPON_TYPE', '쿠폰 유형', 'coupon.coupon_type', 'Y'),
  ('DISCOUNT_TYPE', '할인 방식 유형', 'coupon.discount_type', 'Y'),
  ('BURDEN_TYPE', '비용 부담 유형', 'coupon.burden_type', 'Y'),
  ('COUPON_ISSUE_TYPE', '쿠폰 발급 방식 유형', 'coupon.issue_type', 'Y'),
  ('AUTO_ISSUE_TYPE', '자동 발급 유형', 'coupon.auto_issue_type', 'Y'),
  ('COUPON_STATUS', '쿠폰 상태', 'coupon.status', 'Y'),
  ('MEMBER_COUPON_STATUS', '회원 쿠폰 상태', 'member_coupon.status', 'Y'),
  ('POINT_CHANGE_TYPE', '포인트 변경 유형', 'member_point_history.change_type', 'Y'),
  ('SIZE_FIT_TYPE', '사이즈 평가 유형', 'product_review.size_fit_type', 'Y'),
  ('WIDTH_FIT_TYPE', '발볼 평가 유형', 'product_review.width_fit_type', 'Y'),
  ('REVIEW_STATUS', '리뷰 상태', 'product_review.status', 'Y');

-- 공통 코드 (265행)
INSERT INTO common_code (group_code, code, code_name, sort_order, is_active) VALUES
  ('JOIN_METHOD', 'EMAIL', '이메일', 1, 'Y'),
  ('JOIN_METHOD', 'KAKAO', '카카오', 2, 'Y'),
  ('JOIN_METHOD', 'NAVER', '네이버', 3, 'Y'),
  ('JOIN_METHOD', 'FACEBOOK', '페이스북', 4, 'Y'),
  ('JOIN_METHOD', 'INSTAGRAM', '인스타그램', 5, 'Y'),
  ('JOIN_METHOD', 'GOOGLE', '구글', 6, 'Y'),
  ('JOIN_METHOD', 'APPLE', '애플', 7, 'Y'),
  ('CHANNEL', 'PC_WEB', 'PC 웹', 1, 'Y'),
  ('CHANNEL', 'MOBILE_WEB', '모바일 웹', 2, 'Y'),
  ('CHANNEL', 'APP_IOS', 'iOS 앱', 3, 'Y'),
  ('CHANNEL', 'APP_ANDROID', '안드로이드 앱', 4, 'Y'),
  ('MEMBER_STATUS', 'ACTIVE', '정상', 1, 'Y'),
  ('MEMBER_STATUS', 'DORMANT', '휴면', 2, 'Y'),
  ('MEMBER_STATUS', 'SUSPENDED', '이용 정지', 3, 'Y'),
  ('MEMBER_STATUS', 'WITHDRAWN', '탈퇴', 4, 'Y'),
  ('MEMBER_GENDER', 'F', '여성', 1, 'Y'),
  ('MEMBER_GENDER', 'M', '남성', 2, 'Y'),
  ('TOP_SIZE', 'XS', 'XS', 1, 'Y'),
  ('TOP_SIZE', 'S', 'S', 2, 'Y'),
  ('TOP_SIZE', 'M', 'M', 3, 'Y'),
  ('TOP_SIZE', 'L', 'L', 4, 'Y'),
  ('TOP_SIZE', 'XL', 'XL', 5, 'Y'),
  ('TOP_SIZE', 'XXL', 'XXL', 6, 'Y'),
  ('TOP_SIZE', 'FREE', '프리', 7, 'Y'),
  ('WITHDRAW_REASON_TYPE', 'LOW_USAGE', '이용 빈도 낮음', 1, 'Y'),
  ('WITHDRAW_REASON_TYPE', 'NO_PRODUCT', '원하는 상품 없음', 2, 'Y'),
  ('WITHDRAW_REASON_TYPE', 'PRICE', '가격', 3, 'Y'),
  ('WITHDRAW_REASON_TYPE', 'DELIVERY', '배송', 4, 'Y'),
  ('WITHDRAW_REASON_TYPE', 'SERVICE', '서비스 불만', 5, 'Y'),
  ('WITHDRAW_REASON_TYPE', 'PRIVACY', '개인정보 우려', 6, 'Y'),
  ('WITHDRAW_REASON_TYPE', 'REJOIN', '재가입', 7, 'Y'),
  ('WITHDRAW_REASON_TYPE', 'ETC', '기타', 8, 'Y'),
  ('PROVIDER', 'KAKAO', '카카오', 1, 'Y'),
  ('PROVIDER', 'NAVER', '네이버', 2, 'Y'),
  ('PROVIDER', 'FACEBOOK', '페이스북', 3, 'Y'),
  ('PROVIDER', 'INSTAGRAM', '인스타그램', 4, 'Y'),
  ('PROVIDER', 'GOOGLE', '구글', 5, 'Y'),
  ('PROVIDER', 'APPLE', '애플', 6, 'Y'),
  ('BENEFIT_TYPE', 'COUPON', '쿠폰', 1, 'Y'),
  ('BENEFIT_TYPE', 'POINT', '포인트', 2, 'Y'),
  ('BENEFIT_TYPE', 'EXCHANGE', '무료 교환', 3, 'Y'),
  ('BENEFIT_TYPE', 'PARTNER', '제휴', 4, 'Y'),
  ('BENEFIT_TYPE', 'CS', '전담 고객센터', 5, 'Y'),
  ('BENEFIT_TYPE', 'EVENT', '이벤트', 6, 'Y'),
  ('GRADE_CHANGE_TYPE', 'JOIN', '가입', 1, 'Y'),
  ('GRADE_CHANGE_TYPE', 'MONTHLY', '월 산정', 2, 'Y'),
  ('GRADE_CHANGE_TYPE', 'PROMOTION', '예외 승급', 3, 'Y'),
  ('GRADE_CHANGE_TYPE', 'ADMIN', '관리자 조정', 4, 'Y'),
  ('ACTOR_TYPE', 'CUSTOMER', '고객', 1, 'Y'),
  ('ACTOR_TYPE', 'BRAND', '브랜드 관리자', 2, 'Y'),
  ('ACTOR_TYPE', 'ADMIN', '운영자', 3, 'Y'),
  ('ACTOR_TYPE', 'SYSTEM', '자동', 4, 'Y'),
  ('LOGIN_METHOD', 'PASSWORD', '아이디·비밀번호', 1, 'Y'),
  ('LOGIN_METHOD', 'KAKAO', '카카오', 2, 'Y'),
  ('LOGIN_METHOD', 'NAVER', '네이버', 3, 'Y'),
  ('LOGIN_METHOD', 'FACEBOOK', '페이스북', 4, 'Y'),
  ('LOGIN_METHOD', 'INSTAGRAM', '인스타그램', 5, 'Y'),
  ('LOGIN_METHOD', 'GOOGLE', '구글', 6, 'Y'),
  ('LOGIN_METHOD', 'APPLE', '애플', 7, 'Y'),
  ('LOGIN_METHOD', 'AUTO_LOGIN', '자동 로그인', 8, 'Y'),
  ('LOGIN_RESULT_TYPE', 'SUCCESS', '성공', 1, 'Y'),
  ('LOGIN_RESULT_TYPE', 'WRONG_PASSWORD', '비밀번호 틀림', 2, 'Y'),
  ('LOGIN_RESULT_TYPE', 'LOCKED', '잠김', 3, 'Y'),
  ('LOGIN_RESULT_TYPE', 'DORMANT', '휴면', 4, 'Y'),
  ('LOGIN_RESULT_TYPE', 'SUSPENDED', '이용 정지', 5, 'Y'),
  ('TOKEN_TYPE', 'EMAIL_VERIFY', '가입 이메일 인증', 1, 'Y'),
  ('TOKEN_TYPE', 'PASSWORD_RESET', '비밀번호 재설정', 2, 'Y'),
  ('TOKEN_TYPE', 'EMAIL_CHANGE', '이메일 변경 확인', 3, 'Y'),
  ('TOKEN_TYPE', 'DORMANT_RELEASE', '휴면 해제', 4, 'Y'),
  ('TERMS_TYPE', 'SERVICE', '이용약관', 1, 'Y'),
  ('TERMS_TYPE', 'PRIVACY', '개인정보 수집·이용', 2, 'Y'),
  ('TERMS_TYPE', 'AGE_14', '만 14세 이상 확인', 3, 'Y'),
  ('TERMS_TYPE', 'MARKETING', '마케팅 정보 수신', 4, 'Y'),
  ('TERMS_TYPE', 'SIZE_RECOMMEND', '사이즈 정보 추천', 5, 'Y'),
  ('TERMS_TYPE', 'ORDER_PURCHASE', '구매 조건 확인', 6, 'Y'),
  ('TERMS_TYPE', 'ORDER_SELLER_PRIVACY', '판매자 개인정보 제공', 7, 'Y'),
  ('TERMS_TYPE', 'ORDER_GUEST_PRIVACY', '비회원 개인정보 수집', 8, 'Y'),
  ('AGREE_POINT_TYPE', 'JOIN', '회원가입', 1, 'Y'),
  ('AGREE_POINT_TYPE', 'ORDER', '주문', 2, 'Y'),
  ('AGREE_POINT_TYPE', 'GUEST_ORDER', '비회원 주문', 3, 'Y'),
  ('BRAND_TYPE', 'DESIGNER', '입점 디자이너', 1, 'Y'),
  ('BRAND_TYPE', 'OWN', '자체', 2, 'Y'),
  ('BRAND_TYPE', 'IMPORT', '수입', 3, 'Y'),
  ('BRAND_STATUS', 'ACTIVE', '판매중', 1, 'Y'),
  ('BRAND_STATUS', 'PAUSED', '일시 중지', 2, 'Y'),
  ('BRAND_STATUS', 'CLOSED', '퇴점', 3, 'Y'),
  ('AREA_TYPE', 'JEJU', '제주', 1, 'Y'),
  ('AREA_TYPE', 'REMOTE', '도서산간', 2, 'Y'),
  ('PRODUCT_GENDER', 'WOMEN', '여성', 1, 'Y'),
  ('PRODUCT_GENDER', 'MEN', '남성', 2, 'Y'),
  ('PRODUCT_GENDER', 'UNISEX', '공용', 3, 'Y'),
  ('PRODUCT_STATUS', 'ACTIVE', '판매중', 1, 'Y'),
  ('PRODUCT_STATUS', 'PAUSED', '판매 중지', 2, 'Y'),
  ('PRODUCT_STATUS', 'ENDED', '판매 종료', 3, 'Y'),
  ('PRODUCT_OPTION_STATUS', 'ACTIVE', '판매중', 1, 'Y'),
  ('PRODUCT_OPTION_STATUS', 'PAUSED', '판매 중지', 2, 'Y'),
  ('IMAGE_TYPE', 'MAIN', '대표', 1, 'Y'),
  ('IMAGE_TYPE', 'SUB', '추가', 2, 'Y'),
  ('PART_TYPE', 'OUTER', '겉감', 1, 'Y'),
  ('PART_TYPE', 'LINING', '안감', 2, 'Y'),
  ('PART_TYPE', 'FILLING', '충전재', 3, 'Y'),
  ('PART_TYPE', 'UPPER', '갑피', 4, 'Y'),
  ('PART_TYPE', 'SOLE', '밑창', 5, 'Y'),
  ('CARE_GROUP_TYPE', 'WASH', '물세탁', 1, 'Y'),
  ('CARE_GROUP_TYPE', 'BLEACH', '표백', 2, 'Y'),
  ('CARE_GROUP_TYPE', 'TUMBLE_DRY', '건조기', 3, 'Y'),
  ('CARE_GROUP_TYPE', 'NATURAL_DRY', '자연 건조', 4, 'Y'),
  ('CARE_GROUP_TYPE', 'IRON', '다림질', 5, 'Y'),
  ('CARE_GROUP_TYPE', 'DRYCLEAN', '드라이클리닝', 6, 'Y'),
  ('CARE_GROUP_TYPE', 'WETCLEAN', '웨트클리닝', 7, 'Y'),
  ('ITEM_TYPE', 'CLOTHING', '의류', 1, 'Y'),
  ('ITEM_TYPE', 'SHOES', '신발', 2, 'Y'),
  ('ITEM_TYPE', 'BAG', '가방', 3, 'Y'),
  ('ITEM_TYPE', 'ACC', '잡화', 4, 'Y'),
  ('NOTICE_TYPE', 'CLOTHING', '의류', 1, 'Y'),
  ('NOTICE_TYPE', 'SHOES', '구두·신발', 2, 'Y'),
  ('NOTICE_TYPE', 'BAG', '가방', 3, 'Y'),
  ('NOTICE_TYPE', 'FASHION_ACC', '패션잡화', 4, 'Y'),
  ('NOTICE_TYPE', 'JEWELRY_WATCH', '귀금속·시계', 5, 'Y'),
  ('STOCK_CHANGE_TYPE', 'INBOUND', '입고', 1, 'Y'),
  ('STOCK_CHANGE_TYPE', 'ADJUST', '재고 조정', 2, 'Y'),
  ('STOCK_CHANGE_TYPE', 'ORDER', '주문 차감', 3, 'Y'),
  ('STOCK_CHANGE_TYPE', 'ORDER_RESTORE', '주문 복원', 4, 'Y'),
  ('STOCK_CHANGE_TYPE', 'CLAIM_RESTOCK', '반품·교환 재입고', 5, 'Y'),
  ('STOCK_CHANGE_TYPE', 'EXCHANGE', '교환 차감', 6, 'Y'),
  ('ORDER_TYPE', 'NORMAL', '일반', 1, 'Y'),
  ('ORDER_TYPE', 'GIFT', '선물하기', 2, 'Y'),
  ('ORDER_STATUS', 'PAYMENT_WAITING', '결제 대기', 1, 'Y'),
  ('ORDER_STATUS', 'PAID', '결제 완료', 2, 'Y'),
  ('ORDER_STATUS', 'CANCELLED', '주문 취소', 3, 'Y'),
  ('ORDER_ITEM_STATUS', 'ORDERED', '주문 접수', 1, 'Y'),
  ('ORDER_ITEM_STATUS', 'PREPARING', '상품 준비중', 2, 'Y'),
  ('ORDER_ITEM_STATUS', 'SHIPPING', '배송중', 3, 'Y'),
  ('ORDER_ITEM_STATUS', 'DELIVERED', '배송 완료', 4, 'Y'),
  ('ORDER_ITEM_STATUS', 'CONFIRMED', '구매 확정', 5, 'Y'),
  ('ORDER_ITEM_STATUS', 'CANCELLED', '취소', 6, 'Y'),
  ('ORDER_ITEM_STATUS', 'RETURNED', '반품', 7, 'Y'),
  ('REQUESTER_TYPE', 'CUSTOMER', '고객', 1, 'Y'),
  ('REQUESTER_TYPE', 'BRAND', '브랜드 관리자', 2, 'Y'),
  ('REQUESTER_TYPE', 'ADMIN', '운영자', 3, 'Y'),
  ('CANCEL_REASON_TYPE', 'CHANGE_MIND', '단순 변심', 1, 'Y'),
  ('CANCEL_REASON_TYPE', 'OUT_OF_STOCK', '품절', 2, 'Y'),
  ('CANCEL_REASON_TYPE', 'DELAY', '배송 지연', 3, 'Y'),
  ('CANCEL_REASON_TYPE', 'RETURN', '반품', 4, 'Y'),
  ('CANCEL_REASON_TYPE', 'ADMIN', '관리자 처리', 5, 'Y'),
  ('CANCEL_REASON_TYPE', 'ETC', '기타', 6, 'Y'),
  ('CANCEL_REQUEST_STATUS', 'REQUESTED', '신청', 1, 'Y'),
  ('CANCEL_REQUEST_STATUS', 'COMPLETED', '취소 완료', 2, 'Y'),
  ('CANCEL_REQUEST_STATUS', 'REJECTED', '거부', 3, 'Y'),
  ('CANCEL_REQUEST_STATUS', 'WITHDRAWN', '철회', 4, 'Y'),
  ('CANCEL_ACTION_TYPE', 'REQUEST', '신청', 1, 'Y'),
  ('CANCEL_ACTION_TYPE', 'COMPLETE', '취소 완료', 2, 'Y'),
  ('CANCEL_ACTION_TYPE', 'REJECT', '거부', 3, 'Y'),
  ('CANCEL_ACTION_TYPE', 'WITHDRAW', '철회', 4, 'Y'),
  ('CANCEL_ACTION_TYPE', 'REFUND_COMPLETE', '환불 완료', 5, 'Y'),
  ('CANCEL_ACTION_TYPE', 'REFUND_FAIL', '환불 실패', 6, 'Y'),
  ('CANCEL_ACTION_TYPE', 'STOCK_RESTORE', '재고 복원', 7, 'Y'),
  ('TX_TYPE', 'PAY', '승인', 1, 'Y'),
  ('TX_TYPE', 'CANCEL', '취소', 2, 'Y'),
  ('PAYMENT_TYPE', 'ORDER', '주문 결제', 1, 'Y'),
  ('PAYMENT_TYPE', 'CLAIM_FEE', '반품·교환 배송비', 2, 'Y'),
  ('PAY_METHOD', 'CARD', '신용카드', 1, 'Y'),
  ('PAY_METHOD', 'EASY_PAY', '간편결제', 2, 'Y'),
  ('PAY_METHOD', 'VIRTUAL_ACCOUNT', '가상계좌', 3, 'Y'),
  ('PAY_METHOD', 'BANK_TRANSFER', '실시간 계좌이체', 4, 'Y'),
  ('PAY_METHOD', 'MOBILE', '휴대폰 결제', 5, 'Y'),
  ('EASY_PAY_PROVIDER', 'NAVERPAY', '네이버페이', 1, 'Y'),
  ('EASY_PAY_PROVIDER', 'SSGPAY', 'SSG페이', 2, 'Y'),
  ('EASY_PAY_PROVIDER', 'SMILEPAY', '스마일페이', 3, 'Y'),
  ('EASY_PAY_PROVIDER', 'KAKAOPAY', '카카오페이', 4, 'Y'),
  ('EASY_PAY_PROVIDER', 'TOSSPAY', '토스페이', 5, 'Y'),
  ('EASY_PAY_PROVIDER', 'SAMSUNGPAY', '삼성페이', 6, 'Y'),
  ('EASY_PAY_PROVIDER', 'PAYCO', '페이코', 7, 'Y'),
  ('PG_PROVIDER', 'TOSS', '토스페이먼츠', 1, 'Y'),
  ('PG_PROVIDER', 'INICIS', 'KG이니시스', 2, 'Y'),
  ('PG_PROVIDER', 'KCP', 'NHN KCP', 3, 'Y'),
  ('PG_PROVIDER', 'NICE', '나이스페이', 4, 'Y'),
  ('PAYMENT_STATUS', 'WAITING', '대기', 1, 'Y'),
  ('PAYMENT_STATUS', 'COMPLETED', '완료', 2, 'Y'),
  ('PAYMENT_STATUS', 'FAILED', '실패', 3, 'Y'),
  ('REFUND_METHOD', 'PG_CANCEL', 'PG 취소', 1, 'Y'),
  ('REFUND_METHOD', 'ACCOUNT_TRANSFER', '계좌 환불', 2, 'Y'),
  ('RECEIPT_ISSUE_TYPE', 'ISSUE', '발급', 1, 'Y'),
  ('RECEIPT_ISSUE_TYPE', 'CANCEL', '취소 발급', 2, 'Y'),
  ('USAGE_TYPE', 'INCOME_DEDUCTION', '소득공제', 1, 'Y'),
  ('USAGE_TYPE', 'EXPENSE_PROOF', '지출증빙', 2, 'Y'),
  ('ID_NO_TYPE', 'PHONE', '휴대폰 번호', 1, 'Y'),
  ('ID_NO_TYPE', 'BIZ_NO', '사업자 번호', 2, 'Y'),
  ('ID_NO_TYPE', 'CARD', '현금영수증 카드 번호', 3, 'Y'),
  ('ID_NO_TYPE', 'SELF', '자진발급', 4, 'Y'),
  ('RECEIPT_STATUS', 'REQUESTED', '발급 요청', 1, 'Y'),
  ('RECEIPT_STATUS', 'ISSUED', '발급 완료', 2, 'Y'),
  ('RECEIPT_STATUS', 'FAILED', '발급 실패', 3, 'Y'),
  ('SHIPMENT_STATUS', 'READY', '출고 준비', 1, 'Y'),
  ('SHIPMENT_STATUS', 'INVOICED', '송장 입력', 2, 'Y'),
  ('SHIPMENT_STATUS', 'SHIPPING', '배송중', 3, 'Y'),
  ('SHIPMENT_STATUS', 'DELIVERED', '배송 완료', 4, 'Y'),
  ('EVENT_TYPE', 'PICKED_UP', '집하', 1, 'Y'),
  ('EVENT_TYPE', 'IN_TRANSIT', '이동중', 2, 'Y'),
  ('EVENT_TYPE', 'OUT_FOR_DELIVERY', '배송 출발', 3, 'Y'),
  ('EVENT_TYPE', 'DELIVERED', '배송 완료', 4, 'Y'),
  ('EVENT_TYPE', 'FAILED', '배송 실패', 5, 'Y'),
  ('CLAIM_TYPE', 'RETURN', '반품', 1, 'Y'),
  ('CLAIM_TYPE', 'EXCHANGE', '교환', 2, 'Y'),
  ('CLAIM_REASON_TYPE', 'CHANGE_MIND', '단순 변심', 1, 'Y'),
  ('CLAIM_REASON_TYPE', 'SIZE', '사이즈 안 맞음', 2, 'Y'),
  ('CLAIM_REASON_TYPE', 'COLOR', '색상 다름', 3, 'Y'),
  ('CLAIM_REASON_TYPE', 'DEFECT', '상품 불량', 4, 'Y'),
  ('CLAIM_REASON_TYPE', 'DAMAGED', '배송 중 파손', 5, 'Y'),
  ('CLAIM_REASON_TYPE', 'WRONG_ITEM', '오배송', 6, 'Y'),
  ('CLAIM_REASON_TYPE', 'DELAY', '배송 지연', 7, 'Y'),
  ('CLAIM_REASON_TYPE', 'ETC', '기타', 8, 'Y'),
  ('FAULT_TYPE', 'CUSTOMER', '고객 귀책', 1, 'Y'),
  ('FAULT_TYPE', 'SELLER', '판매자 귀책', 2, 'Y'),
  ('FEE_PAY_METHOD', 'REFUND_DEDUCT', '환불에서 차감', 1, 'Y'),
  ('FEE_PAY_METHOD', 'PAYMENT', '별도 결제', 2, 'Y'),
  ('FEE_PAY_METHOD', 'NONE', '없음', 3, 'Y'),
  ('CLAIM_STATUS', 'REQUESTED', '신청', 1, 'Y'),
  ('CLAIM_STATUS', 'COLLECTING', '회수중', 2, 'Y'),
  ('CLAIM_STATUS', 'COLLECTED', '회수 완료', 3, 'Y'),
  ('CLAIM_STATUS', 'RESHIPPING', '재배송중', 4, 'Y'),
  ('CLAIM_STATUS', 'COMPLETED', '완료', 5, 'Y'),
  ('CLAIM_STATUS', 'REJECTED', '거부', 6, 'Y'),
  ('CLAIM_STATUS', 'WITHDRAWN', '철회', 7, 'Y'),
  ('PICKUP_METHOD', 'PICKUP', '회수 요청', 1, 'Y'),
  ('PICKUP_METHOD', 'SELF_SEND', '고객 직접 발송', 2, 'Y'),
  ('COUPON_TYPE', 'PRODUCT', '상품 쿠폰', 1, 'Y'),
  ('COUPON_TYPE', 'CART', '장바구니 쿠폰', 2, 'Y'),
  ('COUPON_TYPE', 'SHIPPING', '배송비 쿠폰', 3, 'Y'),
  ('DISCOUNT_TYPE', 'RATE', '정률', 1, 'Y'),
  ('DISCOUNT_TYPE', 'AMOUNT', '정액', 2, 'Y'),
  ('BURDEN_TYPE', 'PLATFORM', '플랫폼 부담', 1, 'Y'),
  ('BURDEN_TYPE', 'BRAND', '브랜드 부담', 2, 'Y'),
  ('BURDEN_TYPE', 'SHARED', '나눠 부담', 3, 'Y'),
  ('COUPON_ISSUE_TYPE', 'DOWNLOAD', '내려받기', 1, 'Y'),
  ('COUPON_ISSUE_TYPE', 'AUTO', '자동 발급', 2, 'Y'),
  ('COUPON_ISSUE_TYPE', 'CODE', '쿠폰 번호 입력', 3, 'Y'),
  ('COUPON_ISSUE_TYPE', 'ADMIN', '운영자 지급', 4, 'Y'),
  ('AUTO_ISSUE_TYPE', 'JOIN', '가입', 1, 'Y'),
  ('AUTO_ISSUE_TYPE', 'BIRTHDAY', '생일', 2, 'Y'),
  ('AUTO_ISSUE_TYPE', 'GRADE', '등급 산정', 3, 'Y'),
  ('AUTO_ISSUE_TYPE', 'REVIEW', '리뷰 작성', 4, 'Y'),
  ('COUPON_STATUS', 'ACTIVE', '발급중', 1, 'Y'),
  ('COUPON_STATUS', 'PAUSED', '발급 중지', 2, 'Y'),
  ('MEMBER_COUPON_STATUS', 'ACTIVE', '사용 가능', 1, 'Y'),
  ('MEMBER_COUPON_STATUS', 'USED', '사용', 2, 'Y'),
  ('MEMBER_COUPON_STATUS', 'EXPIRED', '만료', 3, 'Y'),
  ('MEMBER_COUPON_STATUS', 'REVOKED', '회수', 4, 'Y'),
  ('POINT_CHANGE_TYPE', 'EARN_ORDER', '구매 적립', 1, 'Y'),
  ('POINT_CHANGE_TYPE', 'EARN_REVIEW', '리뷰 적립', 2, 'Y'),
  ('POINT_CHANGE_TYPE', 'EARN_EVENT', '이벤트 적립', 3, 'Y'),
  ('POINT_CHANGE_TYPE', 'USE', '주문 사용', 4, 'Y'),
  ('POINT_CHANGE_TYPE', 'USE_CANCEL', '사용 취소', 5, 'Y'),
  ('POINT_CHANGE_TYPE', 'EARN_CANCEL', '적립 회수', 6, 'Y'),
  ('POINT_CHANGE_TYPE', 'EXPIRE', '소멸', 7, 'Y'),
  ('POINT_CHANGE_TYPE', 'ADMIN', '운영자 조정', 8, 'Y'),
  ('SIZE_FIT_TYPE', 'SMALL', '작아요', 1, 'Y'),
  ('SIZE_FIT_TYPE', 'TRUE_TO_SIZE', '정사이즈', 2, 'Y'),
  ('SIZE_FIT_TYPE', 'LARGE', '커요', 3, 'Y'),
  ('WIDTH_FIT_TYPE', 'NARROW', '좁아요', 1, 'Y'),
  ('WIDTH_FIT_TYPE', 'NORMAL', '보통이에요', 2, 'Y'),
  ('WIDTH_FIT_TYPE', 'WIDE', '넓어요', 3, 'Y'),
  ('REVIEW_STATUS', 'ACTIVE', '게시', 1, 'Y'),
  ('REVIEW_STATUS', 'HIDDEN', '숨김', 2, 'Y'),
  ('REVIEW_STATUS', 'DELETED', '삭제', 3, 'Y');

COMMIT;
