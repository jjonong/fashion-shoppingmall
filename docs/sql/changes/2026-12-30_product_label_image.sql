-- 이미 데이터가 있는 DB에 상품 라벨 이미지 표를 더하는 변경분. 한 번만 실행
-- (새로 만드는 DB는 schema.sql에 들어 있어 필요 없음. 예시 행은 넣지 않음)
SET NAMES utf8mb4;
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
ALTER TABLE product_label_image ADD CONSTRAINT fk_product_label_image_product FOREIGN KEY (product_code) REFERENCES product (product_code) ON DELETE CASCADE;
