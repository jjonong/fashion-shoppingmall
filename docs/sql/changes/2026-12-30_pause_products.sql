-- 상품 1000831~1000842를 판매 중지로 바꾸는 변경분 (고객 화면에서 내려감, 주문·리뷰 기록은 그대로)
SET NAMES utf8mb4;
UPDATE product SET status = 'PAUSED', updated_by = 'A:admin01' WHERE product_code BETWEEN '1000831' AND '1000842' AND status = 'ACTIVE';
