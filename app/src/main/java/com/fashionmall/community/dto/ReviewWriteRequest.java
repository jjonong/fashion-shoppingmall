package com.fashionmall.community.dto;

import java.util.List;

/**
 * 리뷰 쓰기·고치기 (사진 파일은 multipart의 photos로 따로).
 *
 * @param keepImages 고칠 때 남길 기존 사진 번호(이 순서로 앞에, 새 사진은 뒤에)
 */
public record ReviewWriteRequest(String orderNo, Integer itemNo, Integer rating, String content, String sizeFitType, String widthFitType,
		Boolean bodyPublic, List<Integer> keepImages) {
}
