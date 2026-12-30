package com.fashionmall.brand.dto;

/**
 * 검수 리포트의 한 줄: 승인하기 전에 확인할 점
 *
 * @param area   고칠 칸 (상품 등록 화면의 칸 이름표와 같음: category, materials, labels…)
 * @param warn   확인할 점이면 true, 알아 두면 좋은 정도면 false (개수에 세지 않음)
 * @param detail 무엇을 보고 그렇게 판단했는지 (없으면 null)
 * @param fix    반려 사유에 넣을 말 (없으면 null)
 * @param ai     AI가 찾았으면 true, 규칙으로 찾았으면 false
 */
public record InspectCheck(String area, boolean warn, String title, String detail, String fix, boolean ai) {
}
