-- 플랫폼 운영사(주식회사 패션몰) 정보를 존재하지 않는 주소·번호로 (2026-12-28)
-- 이미 데이터가 있는 DB에만 실행. 새로 만드는 DB는 seed.sql에 들어 있음. 여러 번 실행해도 결과가 같음
SET NAMES utf8mb4;
START TRANSACTION;
UPDATE seller
   SET ceo_name = '임혜원', mail_order_no = '2026-서울한빛-00001', biz_zipcode = '00100', biz_address1 = '서울특별시 한빛구 에이치몰로 100',
       biz_address2 = '에이치몰타워 20층', cs_phone = '02-0123-4567', cs_email = 'help@hmall.example', updated_at = updated_at
 WHERE seller_id = 'fashionmall';
UPDATE brand SET as_phone = '02-0123-4567', updated_at = updated_at WHERE as_phone = '1588-0000';
UPDATE product_notice SET as_phone = '02-0123-4567', updated_at = updated_at WHERE as_phone = '1588-0000';
COMMIT;
