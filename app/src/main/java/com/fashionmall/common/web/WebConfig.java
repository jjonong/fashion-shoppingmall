package com.fashionmall.common.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.fashionmall.brand.web.PartnerInterceptor;
import com.fashionmall.member.web.AutoLoginInterceptor;

/** API 앞에 자동 로그인 (로그인·로그아웃·결제사 웹훅·브랜드 관리자 센터는 제외), 브랜드 관리자 센터는 브랜드 관리자 세션 확인 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

	private final AutoLoginInterceptor autoLogin;
	private final PartnerInterceptor partner;

	private final boolean demo;

	/** @param demo 연습용 기능(화면에 보이는 인증번호, 연습용 소셜 로그인·검수·지급·배송 버튼). 값이 없으면 끔 */
	public WebConfig(AutoLoginInterceptor autoLogin, PartnerInterceptor partner, @Value("${fashionmall.demo.enabled:false}") boolean demo) {
		this.demo = demo;
		this.autoLogin = autoLogin;
		this.partner = partner;
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		if (!demo) {
			registry.addInterceptor(DemoGate.sends()).addPathPatterns(DemoGate.SENDS);
			registry.addInterceptor(DemoGate.shortcuts()).addPathPatterns(DemoGate.SHORTCUTS);
		}
		registry.addInterceptor(autoLogin).addPathPatterns("/api/**")
				.excludePathPatterns("/api/login", "/api/logout", "/api/payments/toss/webhook", "/api/partner/**");
		registry.addInterceptor(partner).addPathPatterns("/api/partner/**")
				.excludePathPatterns("/api/partner/me", "/api/partner/login", "/api/partner/login/**", "/api/partner/logout");
	}

}
