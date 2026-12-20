package com.fashionmall.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.order.dto.CartAddLine;
import com.fashionmall.order.dto.CartGroup;
import com.fashionmall.order.dto.CartLine;
import com.fashionmall.order.dto.CartView;
import com.fashionmall.order.service.CartException;
import com.fashionmall.order.service.CartService;

/**
 * 장바구니. 기초 데이터: minseo22는 코트(1000123, 아뜰리에 눈) 옵션 4를 1개 담아 둠, hyunwoo88은 비어 있음.
 * 트레드 랩(tread-lab)은 기본 배송비 3,000원·30만 원 이상 무료, 1000202 옵션 3은 재고 0.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CartServiceTest {

	static final String ME = "hyunwoo88";

	@Autowired
	CartService cart;

	@Autowired
	JdbcTemplate jdbc;

	private CartLine line(CartView v, String key) {
		return v.groups().stream().flatMap(g -> g.lines().stream()).filter(l -> l.getKey().equals(key)).findFirst().orElseThrow();
	}

	private CartGroup group(CartView v, String brandId) {
		return v.groups().stream().filter(g -> g.brandId().equals(brandId)).findFirst().orElseThrow();
	}

	@Test
	void 담아_둔_장바구니는_브랜드별로_현재가와_옵션_이름() {
		CartView v = cart.view("minseo22", null);
		assertThat(v.lineCount()).isEqualTo(1);
		CartLine l = line(v, "1000123-4");
		assertThat(l.getBrandNameEn()).isNotBlank();
		assertThat(l.getBrandColorName()).isNotBlank();
		assertThat(l.getSizeLabel()).isNotBlank();
		assertThat(l.getStatus()).isEqualTo(CartLine.Status.ON_SALE);
		assertThat(l.getLineAmount()).isEqualTo(398000);
		assertThat(l.getImageUrl()).startsWith("https://");
		// 아뜰리에 눈은 5만 원 이상 무료 배송
		assertThat(v.shippingFee()).isZero();
		assertThat(v.payAmount()).isEqualTo(398000);
		assertThat(v.listAmount()).isEqualTo(l.getListAmount()).isGreaterThanOrEqualTo(v.productAmount());
		assertThat(v.groups().get(0).brandNameKo()).isNotBlank();
		assertThat(cart.count("minseo22")).isEqualTo(1);
	}

	@Test
	void 같은_옵션을_다시_담으면_수량을_더하고_한도를_넘으면_하나도_담지_않는다() {
		cart.add(ME, List.of(new CartAddLine("1000501", 1, 2)));
		cart.add(ME, List.of(new CartAddLine("1000501", 1, 3)));
		assertThat(line(cart.view(ME, null), "1000501-1").getQuantity()).isEqualTo(5);

		// 1000501 옵션 1 재고 6개: 5개 있는데 2개 더 → 실패, 같이 보낸 다른 옵션도 담기지 않음(롤백은 테스트 트랜잭션 안이라 직접 확인)
		assertThatThrownBy(() -> cart.add(ME, List.of(new CartAddLine("1000501", 2, 1), new CartAddLine("1000501", 1, 2))))
				.isInstanceOf(CartException.class).hasMessageEndingWith("장바구니에 5개가 있어 1개까지 더 담을 수 있습니다.");
		assertThatThrownBy(() -> cart.add(ME, List.of(new CartAddLine("1000123", 3, 11)))).hasMessageContaining("10개까지");
		assertThatThrownBy(() -> cart.add(ME, List.of(new CartAddLine("1000123", 3, 0)))).isInstanceOf(CartException.class);
	}

	@Test
	void 품절_옵션과_판매하지_않는_상품은_담을_수_없다() {
		assertThatThrownBy(() -> cart.add(ME, List.of(new CartAddLine("1000202", 3, 1)))).hasMessageContaining("품절");
		assertThatThrownBy(() -> cart.add(ME, List.of(new CartAddLine("1000202", 99, 1)))).hasMessage("판매하지 않는 상품입니다.");
		jdbc.update("UPDATE product SET status = 'PAUSED' WHERE product_code = '1000124'");
		assertThatThrownBy(() -> cart.add(ME, List.of(new CartAddLine("1000124", 1, 1)))).hasMessage("판매하지 않는 상품입니다.");
		assertThatThrownBy(() -> cart.add(ME, List.of()))
				.hasMessage("담을 옵션을 골라 주세요.");
	}

	@Test
	void 배송비는_브랜드별로_무료_배송_기준과_고른_상품으로() {
		cart.add(ME, List.of(new CartAddLine("1000501", 1, 1), new CartAddLine("1000124", 1, 1)));
		CartView v = cart.view(ME, null);
		CartGroup tread = group(v, "tread-lab");
		assertThat(tread.productAmount()).isEqualTo(239000);
		assertThat(tread.shippingFee()).isEqualTo(3000);
		assertThat(tread.freeShippingLeft()).isEqualTo(300000 - 239000);
		assertThat(group(v, "atelier-noon").shippingFee()).isZero(); // 99,000 ≥ 50,000
		assertThat(v.payAmount()).isEqualTo(239000 + 99000 + 3000);
		// 위가 최근에 담은 브랜드 (같은 시각이면 상품 코드 순이라 여기서는 순서를 보지 않음)

		// 2개면 30만 원을 넘어 무료
		cart.changeQuantity(ME, "1000501", 1, 2);
		assertThat(group(cart.view(ME, null), "tread-lab").shippingFee()).isZero();

		// 고르지 않은 줄은 합계·배송비에서 뺌
		CartView off = cart.view(ME, Set.of("1000501-1"));
		assertThat(line(off, "1000501-1").isSelected()).isFalse();
		assertThat(group(off, "tread-lab").shippingFee()).isZero();
		assertThat(off.selectedCount()).isEqualTo(1);
		assertThat(off.payAmount()).isEqualTo(99000);
	}

	@Test
	void 판매_종료_품절_재고보다_많이_담긴_줄은_보여_주되_합계에서_뺀다() {
		cart.add(ME, List.of(new CartAddLine("1000124", 1, 1), new CartAddLine("1000126", 1, 3), new CartAddLine("1000201", 1, 1)));
		jdbc.update("UPDATE product SET status = 'ENDED', ended_at = NOW() WHERE product_code = '1000124'");
		jdbc.update("UPDATE product_option_stock SET stock_qty = 2 WHERE product_code = '1000126' AND option_no = 1");
		jdbc.update("UPDATE product_option_stock SET stock_qty = 0 WHERE product_code = '1000201' AND option_no = 1");
		CartView v = cart.view(ME, null);
		assertThat(line(v, "1000124-1").getStatus()).isEqualTo(CartLine.Status.ENDED);
		assertThat(line(v, "1000126-1").getStatus()).isEqualTo(CartLine.Status.OVER_STOCK);
		assertThat(line(v, "1000126-1").getMaxQty()).isEqualTo(2);
		assertThat(line(v, "1000201-1").getStatus()).isEqualTo(CartLine.Status.SOLD_OUT);
		assertThat(v.lineCount()).isEqualTo(3);
		assertThat(v.selectedCount()).isZero();
		assertThat(v.payAmount()).isZero();
		// 재고에 맞게 줄이면 다시 주문 가능
		cart.changeQuantity(ME, "1000126", 1, 2);
		assertThat(line(cart.view(ME, null), "1000126-1").isOrderable()).isTrue();
		assertThatThrownBy(() -> cart.changeQuantity(ME, "1000126", 1, 3)).hasMessageContaining("재고가 2개");
		assertThatThrownBy(() -> cart.changeQuantity(ME, "1000201", 1, 1)).hasMessageContaining("품절");
	}

	@Test
	void 옵션을_바꾸면_수량은_그대로이고_이미_담긴_옵션이면_합친다() {
		cart.add(ME, List.of(new CartAddLine("1000123", 1, 2), new CartAddLine("1000123", 2, 1)));
		cart.changeOption(ME, "1000123", 1, 3);
		CartView v = cart.view(ME, null);
		assertThat(line(v, "1000123-3").getQuantity()).isEqualTo(2);
		cart.changeOption(ME, "1000123", 3, 2);
		v = cart.view(ME, null);
		assertThat(v.lineCount()).isEqualTo(1);
		assertThat(line(v, "1000123-2").getQuantity()).isEqualTo(3);
		assertThatThrownBy(() -> cart.changeOption(ME, "1000123", 1, 2)).isInstanceOf(CartService.CartLineNotFoundException.class);
	}

	@Test
	void 지우기는_고른_줄만() {
		cart.add(ME, List.of(new CartAddLine("1000123", 1, 1), new CartAddLine("1000123", 2, 1), new CartAddLine("1000301", 1, 1)));
		cart.remove(ME, List.of("1000123-1", "1000301-1", "틀린키", "1000123-x"));
		CartView v = cart.view(ME, null);
		assertThat(v.lineCount()).isEqualTo(1);
		assertThat(line(v, "1000123-2").getQuantity()).isEqualTo(1);
		assertThat(jdbc.queryForObject("SELECT created_by = 'hyunwoo88' AND updated_by = 'hyunwoo88' FROM cart_item WHERE member_id = ?",
				Boolean.class, ME)).isTrue();
	}
}
