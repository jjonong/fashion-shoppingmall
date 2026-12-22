package com.fashionmall.brand.service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.fashionmall.brand.mapper.PartnerProductMapper;
import com.fashionmall.common.photo.UploadedProductPhotos;
import com.fashionmall.common.upload.ProductPhotoStore;

/**
 * 브랜드 관리자가 올린 상품 사진 (DemoPhotos가 상품 사진을 고를 때 묻는 곳).
 * 상품 목록·장바구니 등 상품마다 묻기 때문에 상품 코드별로 메모리에 두고, 상품을 저장하면 그 상품만 지운다(트랜잭션이 끝난 뒤에도 한 번 더).
 * 서버 1대 기준(여러 대면 저장할 때 다른 서버에도 알려야 함).
 */
@Component
public class ProductPhotoCache implements UploadedProductPhotos {

	private static final Uploaded NONE = new Uploaded(null, List.of());

	private final PartnerProductMapper mapper;
	private final Map<String, Uploaded> cache = new ConcurrentHashMap<>();

	public ProductPhotoCache(PartnerProductMapper mapper) {
		this.mapper = mapper;
	}

	@Override
	public Uploaded find(String productCode) {
		if (productCode == null) {
			return null;
		}
		Uploaded u = cache.computeIfAbsent(productCode, this::load);
		return u == NONE ? null : u;
	}

	private Uploaded load(String productCode) {
		List<String> urls = mapper.findImageUrls(productCode);
		String list = mapper.findListImageUrl(productCode);
		boolean any = urls.stream().anyMatch(ProductPhotoCache::uploaded) || uploaded(list);
		if (!any) {
			return NONE;
		}
		return new Uploaded(uploaded(list) ? list : null, urls.stream().map(u -> uploaded(u) ? u : null).toList());
	}

	static boolean uploaded(String url) {
		return url != null && url.startsWith(ProductPhotoStore.URL_PREFIX);
	}

	/** 상품 사진이 바뀜: 지금 지우고, 트랜잭션이 끝난 뒤(커밋·롤백)에도 지움 (그 사이 다른 요청이 옛 값을 넣었을 수 있어서) */
	public void evict(String productCode) {
		cache.remove(productCode);
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCompletion(int status) {
					cache.remove(productCode);
				}
			});
		}
	}
}
