package com.fashionmall.brand.service;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.benefit.service.BenefitException;
import com.fashionmall.brand.domain.Brand;
import com.fashionmall.brand.mapper.BrandMapper;

/** 브랜드 찜: 행 추가·삭제와 브랜드 찜 수 ±1을 한 트랜잭션에, 원하는 상태를 받아 맞춤(두 번 눌러도 수가 어긋나지 않음) */
@Service
public class BrandLikeService {

	public record Result(boolean liked, int likeCount) {
	}

	private final BrandMapper brandMapper;

	public BrandLikeService(BrandMapper brandMapper) {
		this.brandMapper = brandMapper;
	}

	/** 찜은 운영 중인 브랜드만, 해제는 퇴점·일시 중지 브랜드도 */
	@Transactional
	public Result setLike(String memberId, String brandId, boolean like) {
		Brand b = brandId == null ? null : brandMapper.findBrand(brandId);
		if (b == null) {
			throw new BenefitException("없는 브랜드입니다.");
		}
		if (like) {
			if (!"ACTIVE".equals(b.getStatus())) {
				throw new BenefitException("지금 운영하지 않는 브랜드입니다.");
			}
			try {
				brandMapper.insertLike(memberId, brandId);
				brandMapper.addLikeCount(brandId, 1);
			} catch (DuplicateKeyException alreadyLiked) {
				// 이미 찜함: 그대로
			}
		} else if (brandMapper.deleteLike(memberId, brandId) > 0) {
			brandMapper.addLikeCount(brandId, -1);
		}
		return new Result(like, brandMapper.findBrand(brandId).getLikeCount());
	}
}
