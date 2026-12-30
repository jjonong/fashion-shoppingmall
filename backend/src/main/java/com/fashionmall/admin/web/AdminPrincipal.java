package com.fashionmall.admin.web;

import java.io.Serializable;
import java.util.Set;

/** 로그인한 운영자와 지금 권한 (요청마다 DB에서 다시 읽음) */
public record AdminPrincipal(String adminId, String name, String roleCode, String roleName, Set<String> permissions) implements Serializable {

	public boolean can(String permission) {
		return permissions.contains(permission);
	}

	/** 등록자·수정자 값 */
	public String actor() {
		return "A:" + adminId;
	}
}
