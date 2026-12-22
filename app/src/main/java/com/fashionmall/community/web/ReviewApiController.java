package com.fashionmall.community.web;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.core.io.FileSystemResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;
import org.springframework.web.multipart.MultipartFile;

import com.fashionmall.common.upload.ReviewPhotoStore;
import com.fashionmall.common.web.ApiError;
import com.fashionmall.common.web.PageData;
import com.fashionmall.community.dto.ReviewWriteRequest;
import com.fashionmall.community.service.ReviewNotFoundException;
import com.fashionmall.community.service.ReviewWriteException;
import com.fashionmall.community.service.ReviewWriteService;
import com.fashionmall.member.web.LoginMember;

/**
 * 리뷰 쓰기 API (로그인 회원 본인: 비로그인 401, 남의 주문 404, 쓸 수 없으면 400 문장) + 리뷰 사진 보기.
 * 쓰기·고치기는 사진 때문에 multipart(data = JSON, photos = 파일)라 다른 사이트의 폼이 보내지 못하게 X-Requested-With 머리글을 요구한다
 * (폼은 머리글을 붙일 수 없음, 세션 쿠키 same-site=lax와 함께).
 */
@RestController
public class ReviewApiController {

	static final String FETCH = "fetch";

	private final ReviewWriteService service;
	private final ReviewPhotoStore store;

	public ReviewApiController(ReviewWriteService service, ReviewPhotoStore store) {
		this.service = service;
		this.store = store;
	}

	/** 내 리뷰: 쓸 수 있는 리뷰 + 내가 쓴 리뷰 */
	@GetMapping("/api/my/reviews")
	public ResponseEntity<?> mine(@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		return run(() -> PageData.of(service.mine(login.getMemberId())));
	}

	/** 쓰기 화면 (이미 쓴 리뷰면 고치기 화면) */
	@GetMapping("/api/my/reviews/form")
	public ResponseEntity<?> form(@RequestParam String order, @RequestParam String item,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		Integer itemNo = number(item);
		if (itemNo == null) {
			return notFound();
		}
		return run(() -> PageData.of(service.form(login.getMemberId(), order, itemNo)));
	}

	@PostMapping(value = "/api/my/reviews", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<?> write(@RequestPart("data") ReviewWriteRequest data,
			@RequestPart(name = "photos", required = false) List<MultipartFile> photos,
			@RequestHeader(name = "X-Requested-With", required = false) String requestedWith,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		if (!FETCH.equals(requestedWith)) {
			return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiError.of("화면에서 다시 시도해 주세요."));
		}
		return run(() -> service.write(login.getMemberId(), data, photos));
	}

	@PostMapping(value = "/api/my/reviews/{orderNo}/{itemNo}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<?> edit(@PathVariable String orderNo, @PathVariable int itemNo, @RequestPart("data") ReviewWriteRequest data,
			@RequestPart(name = "photos", required = false) List<MultipartFile> photos,
			@RequestHeader(name = "X-Requested-With", required = false) String requestedWith,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		if (!FETCH.equals(requestedWith)) {
			return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiError.of("화면에서 다시 시도해 주세요."));
		}
		return run(() -> service.edit(login.getMemberId(), orderNo, itemNo, data, photos));
	}

	@PostMapping("/api/my/reviews/{orderNo}/{itemNo}/delete")
	public ResponseEntity<?> delete(@PathVariable String orderNo, @PathVariable int itemNo,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		return run(() -> {
			service.delete(login.getMemberId(), orderNo, itemNo);
			return Map.of("ok", true);
		});
	}

	/** 리뷰 사진: 게시 중인 리뷰의 사진, 또는 내 리뷰(숨김 포함)의 사진만 */
	@GetMapping("/api/files/reviews/{folder}/{name}")
	public ResponseEntity<?> photo(@PathVariable String folder, @PathVariable String name,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		Path p = store.find(folder, name).orElse(null);
		String url = ReviewPhotoStore.URL_PREFIX + folder + "/" + name;
		if (p == null || !service.canView(url, login == null ? null : login.getMemberId())) {
			return ResponseEntity.notFound().build();
		}
		return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
				.header("X-Content-Type-Options", "nosniff").body(new FileSystemResource(p));
	}

	interface Action {
		Object run();
	}

	private static ResponseEntity<?> run(Action action) {
		try {
			return ResponseEntity.ok(action.run());
		} catch (ReviewNotFoundException e) {
			return notFound();
		} catch (ReviewWriteException | ReviewPhotoStore.PhotoException e) {
			return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
		}
	}

	private static Integer number(String s) {
		try {
			return Integer.parseInt(s);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static ResponseEntity<?> notFound() {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of("리뷰를 찾을 수 없습니다."));
	}

	private static ResponseEntity<ApiError> needLogin() {
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiError.of("로그인이 필요합니다."));
	}
}
