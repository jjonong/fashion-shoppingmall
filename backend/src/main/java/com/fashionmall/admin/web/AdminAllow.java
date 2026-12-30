package com.fashionmall.admin.web;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 운영자 API가 요구하는 권한. 이 표시가 없는 {@code /api/admin/**} 주소는 {@link AdminInterceptor}가 막는다
 * (권한을 빠뜨린 새 주소가 열리지 않게).
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AdminAllow {

	/** 로그인 전에도 (로그인·로그아웃·지금 로그인한 운영자) */
	String OPEN = "OPEN";
	/** 로그인한 운영자면 누구나 */
	String ANY = "ANY";

	/** {@link #OPEN}, {@link #ANY} 또는 운영자 권한 유형 */
	String value();
}
