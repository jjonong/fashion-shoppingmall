package com.fashionmall.product.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.product.domain.Product;
import com.fashionmall.product.dto.LikeResult;
import com.fashionmall.product.mapper.ProductLikeMapper;
import com.fashionmall.product.mapper.ProductMapper;

/**
 * 상품 찜. 찜 행과 상품 집계의 찜 수를 한 트랜잭션에서 바꾼다.
 * <p>
 * 누를 때마다 뒤집지 않고 "찜함 / 찜 안 함" 상태를 받아 맞춘다: 두 번 눌리거나 요청이 겹쳐도 결과가 같고 찜 수가 어긋나지 않음
 * (이미 그 상태면 아무것도 바꾸지 않음).
 */
@Service
public class ProductLikeService {

	private final ProductMapper productMapper;
	private final ProductLikeMapper likeMapper;
	private final Clock clock;

	public ProductLikeService(ProductMapper productMapper, ProductLikeMapper likeMapper, Clock clock) {
		this.productMapper = productMapper;
		this.likeMapper = likeMapper;
		this.clock = clock;
	}

	/**
	 * @param like true = 찜, false = 찜 해제
	 * @return 고객에게 보이지 않는 상품(상세 노출 조건과 같음)이면 빈 값 (찜한 적 있는 상품의 해제는 보이지 않아도 됨)
	 */
	@Transactional
	public Optional<LikeResult> setLike(String memberId, String productCode, boolean like) {
		if (!like && productCode != null && likeMapper.deleteLike(memberId, productCode) > 0) {
			// 해제는 판매 중지·검수 전이 된 상품도 (마이페이지 찜 목록에서)
			likeMapper.addLikeCount(productCode, -1, memberId);
			return Optional.of(new LikeResult(false, likeMapper.findLikeCount(productCode)));
		}
		Product p = productMapper.findVisibleProduct(productCode, LocalDateTime.now(clock));
		if (p == null) {
			return Optional.empty();
		}
		String pc = p.getProductCode();
		if (like) {
			try {
				likeMapper.insertLike(memberId, pc, p.getSalePrice()); // 찜 당시 판매가
				likeMapper.addLikeCount(pc, 1, memberId);
			} catch (DuplicateKeyException alreadyLiked) {
				// 이미 찜함: 그대로
			}
		} else if (likeMapper.deleteLike(memberId, pc) > 0) {
			likeMapper.addLikeCount(pc, -1, memberId);
		}
		return Optional.of(new LikeResult(like, likeMapper.findLikeCount(pc)));
	}

	@Transactional(readOnly = true)
	public boolean isLiked(String memberId, String productCode) {
		return memberId != null && likeMapper.existsLike(memberId, productCode);
	}
}
