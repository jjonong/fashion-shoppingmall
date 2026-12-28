-- 이미 데이터가 있는 DB에 상품 문의(상품 상세 Q&A) 표 2개를 더하는 변경분 (새로 만드는 DB는 schema.sql·seed.sql에 들어 있어 필요 없음)
-- 예시 문의 14건과 공통 코드도 함께. 한 번만 실행
SET NAMES utf8mb4;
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

ALTER TABLE product_question ADD CONSTRAINT fk_product_question_product FOREIGN KEY (product_code) REFERENCES product (product_code);
ALTER TABLE product_question ADD CONSTRAINT fk_product_question_member_account FOREIGN KEY (member_id) REFERENCES member_account (member_id);
ALTER TABLE product_question_answer ADD CONSTRAINT fk_product_question_answer_product_question FOREIGN KEY (product_code, question_no) REFERENCES product_question (product_code, question_no) ON DELETE CASCADE;

INSERT INTO common_code_group (group_code, group_name, description, is_active, created_by, updated_by) VALUES
  ('QUESTION_TYPE', '상품 문의 유형', 'product_question.question_type', 'Y', 'A:admin01', 'A:admin01'),
  ('QUESTION_STATUS', '상품 문의 상태', 'product_question.status', 'Y', 'A:admin01', 'A:admin01');

INSERT INTO common_code (group_code, code, code_name, sort_order, is_active, created_by, updated_by) VALUES
  ('QUESTION_TYPE', 'SIZE', '사이즈', 1, 'Y', 'A:admin01', 'A:admin01'),
  ('QUESTION_TYPE', 'RESTOCK', '재입고', 2, 'Y', 'A:admin01', 'A:admin01'),
  ('QUESTION_TYPE', 'DELIVERY', '배송', 3, 'Y', 'A:admin01', 'A:admin01'),
  ('QUESTION_TYPE', 'PRODUCT', '상품 정보', 4, 'Y', 'A:admin01', 'A:admin01'),
  ('QUESTION_TYPE', 'ETC', '기타', 5, 'Y', 'A:admin01', 'A:admin01'),
  ('QUESTION_STATUS', 'ACTIVE', '게시', 1, 'Y', 'A:admin01', 'A:admin01'),
  ('QUESTION_STATUS', 'HIDDEN', '숨김', 2, 'Y', 'A:admin01', 'A:admin01'),
  ('QUESTION_STATUS', 'DELETED', '삭제', 3, 'Y', 'A:admin01', 'A:admin01');

INSERT INTO product_question (product_code, question_no, member_id, question_type, question_content, is_secret, status, hide_reason, hidden_at, created_by, updated_by, created_at, updated_at) VALUES
  ('1000123', 1, 'yuna95', 'SIZE', '키 164cm에 평소 S를 입는데, 안에 두꺼운 니트를 입으면 M이 나을까요?', 'N', 'ACTIVE', DEFAULT, DEFAULT, 'yuna95', 'yuna95', '2026-10-29 21:14:00', '2026-10-29 21:14:00'),
  ('1000126', 1, 'hyunwoo88', 'SIZE', '남자가 입어도 될까요? 178cm에 72kg입니다.', 'N', 'ACTIVE', DEFAULT, DEFAULT, 'hyunwoo88', 'hyunwoo88', '2026-11-01 11:40:00', '2026-11-01 11:40:00'),
  ('1000124', 1, 'haeun21', 'PRODUCT', '집에서 손세탁해도 줄어들지 않나요?', 'N', 'ACTIVE', DEFAULT, DEFAULT, 'haeun21', 'haeun21', '2026-11-02 18:25:00', '2026-11-02 18:25:00'),
  ('1000202', 1, 'yerink', 'PRODUCT', '비 오는 날 신어도 괜찮을까요?', 'N', 'ACTIVE', DEFAULT, DEFAULT, 'yerink', 'yerink', '2026-11-05 08:50:00', '2026-11-05 08:50:00'),
  ('1000201', 1, 'jiwoo01', 'SIZE', '발볼이 넓은 편인데 한 사이즈 크게 사는 게 좋을까요?', 'N', 'ACTIVE', DEFAULT, DEFAULT, 'jiwoo01', 'jiwoo01', '2026-11-12 12:33:00', '2026-11-12 12:33:00'),
  ('1000123', 2, 'jiaa7', 'PRODUCT', '캐시미어가 몇 퍼센트 들어 있나요? 보풀이 많이 생기는 편인지도 궁금합니다.', 'N', 'ACTIVE', DEFAULT, DEFAULT, 'jiaa7', 'jiaa7', '2026-11-14 13:02:00', '2026-11-14 13:02:00'),
  ('1000301', 1, 'dahye9', 'PRODUCT', '휴대폰이 큰 편인데 지퍼를 닫고 넣을 수 있을까요?', 'N', 'ACTIVE', DEFAULT, DEFAULT, 'dahye9', 'dahye9', '2026-11-15 10:22:00', '2026-11-15 10:22:00'),
  ('1000123', 3, 'somin12', 'ETC', '선물하려고 하는데 받는 분 체형 때문에 사이즈를 상담하고 싶어요. 172cm, 60kg입니다.', 'Y', 'ACTIVE', DEFAULT, DEFAULT, 'somin12', 'somin12', '2026-11-18 22:10:00', '2026-11-18 22:10:00'),
  ('1000123', 4, 'nari4', 'DELIVERY', '금요일에 주문하면 언제쯤 받을 수 있을까요?', 'N', 'ACTIVE', DEFAULT, DEFAULT, 'nari4', 'nari4', '2026-11-19 09:31:00', '2026-11-19 09:31:00'),
  ('1000303', 1, 'seoyeon11', 'ETC', '다른 곳에서 더 싸게 파는 가게를 알려 드릴게요. 연락 주세요!', 'N', 'HIDDEN', '광고·도배', '2026-11-20 09:30:00', 'seoyeon11', 'A:cs_admin', '2026-11-20 03:15:00', '2026-11-20 09:30:00'),
  ('1000123', 5, 'hanbyul3', 'SIZE', '키가 158cm인데 기장 수선이 가능할까요? 밑단 여유분이 있는지 알려 주세요.', 'N', 'ACTIVE', DEFAULT, DEFAULT, 'hanbyul3', 'hanbyul3', '2026-11-21 20:48:00', '2026-11-21 20:48:00'),
  ('1000201', 2, 'seojun7', 'RESTOCK', '280 사이즈도 나올 계획이 있나요?', 'N', 'ACTIVE', DEFAULT, DEFAULT, 'seojun7', 'seojun7', '2026-11-26 19:05:00', '2026-11-26 19:05:00'),
  ('1000129', 1, 'chaewon2', 'PRODUCT', '비침이 있는 편인가요? 안에 이너를 꼭 입어야 할지 궁금해요.', 'N', 'ACTIVE', DEFAULT, DEFAULT, 'chaewon2', 'chaewon2', '2026-11-28 15:17:00', '2026-11-28 15:17:00'),
  ('1000301', 2, 'eunji88', 'DELIVERY', '이번 주말까지 꼭 받아야 하는데 가능할까요? 선물용입니다.', 'Y', 'ACTIVE', DEFAULT, DEFAULT, 'eunji88', 'eunji88', '2026-11-29 23:12:00', '2026-11-29 23:12:00');

INSERT INTO product_question_answer (product_code, question_no, answer_content, created_by, updated_by, created_at, updated_at) VALUES
  ('1000123', 1, '두꺼운 니트까지 입으셔도 S로 충분합니다. 품이 여유 있는 핏이라 M은 어깨가 내려올 수 있습니다.', 'B:an_admin', 'B:an_admin', '2026-10-30 10:20:00', '2026-10-30 10:20:00'),
  ('1000126', 1, '오버핏이라 L로 편하게 입으실 수 있습니다. 어깨 단면은 사이즈 정보 표를 참고해 주세요.', 'B:an_admin', 'B:an_admin', '2026-11-02 09:55:00', '2026-11-02 09:55:00'),
  ('1000124', 1, '찬물에 울 전용 세제로 가볍게 손세탁하신 뒤 뉘어 말리시면 됩니다. 비틀어 짜거나 건조기를 쓰시면 줄어들 수 있습니다.', 'B:an_admin', 'B:an_admin', '2026-11-03 10:12:00', '2026-11-03 10:12:00'),
  ('1000202', 1, '스웨이드는 물에 약해 비 오는 날은 피해 주세요. 신기 전에 방수 스프레이를 뿌리시면 얼룩을 줄일 수 있습니다.', 'B:ms_admin', 'B:ms_admin', '2026-11-05 14:02:00', '2026-11-05 14:02:00'),
  ('1000201', 1, '발볼이 넓으시면 한 사이즈 크게 권해 드립니다. 가죽이라 신으실수록 조금 늘어납니다.', 'B:ms_admin', 'B:ms_admin', '2026-11-12 17:20:00', '2026-11-12 17:20:00'),
  ('1000123', 2, '울 90%, 캐시미어 10%입니다. 마찰이 잦은 소매 안쪽은 보풀이 생길 수 있어 옷솔로 가볍게 빗어 주시면 오래 입으실 수 있습니다.', 'B:an_admin', 'B:an_admin', '2026-11-14 16:45:00', '2026-11-14 16:45:00'),
  ('1000301', 1, '가로 폭이 넉넉해 큰 휴대폰도 들어갑니다. 두꺼운 케이스를 끼우셨다면 상품 정보의 치수를 확인해 주세요.', 'B:hb_admin', 'B:hb_admin', '2026-11-15 15:30:00', '2026-11-15 15:30:00'),
  ('1000123', 3, 'M을 권해 드립니다. 팔이 긴 편이시면 소매 기장이 살짝 짧게 느껴지실 수 있습니다.', 'B:an_admin', 'B:an_admin', '2026-11-19 09:40:00', '2026-11-19 09:40:00'),
  ('1000123', 4, '영업일 기준 1~2일 안에 출고합니다. 금요일 오후 주문은 보통 월요일에 출고되어 화~수요일에 받으실 수 있습니다.', 'B:an_admin', 'B:an_admin', '2026-11-19 11:05:00', '2026-11-19 11:05:00');

UPDATE common_code SET code_name = '리뷰·문의 숨김' WHERE group_code = 'ADMIN_PERMISSION_TYPE' AND code = 'REVIEW_HIDE';
