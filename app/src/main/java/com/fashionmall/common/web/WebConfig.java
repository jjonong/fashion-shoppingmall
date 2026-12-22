package com.fashionmall.common.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.fashionmall.member.web.AutoLoginInterceptor;

/** API 앞에 자동 로그인 (로그인·로그아웃·결제사 웹훅은 제외) */
@Configuration
public class WebConfig implements WebMvcConfigurer {

	private final AutoLoginInterceptor autoLogin;

	public WebConfig(AutoLoginInterceptor autoLogin) {
		this.autoLogin = autoLogin;
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(autoLogin).addPathPatterns("/api/**")
				.excludePathPatterns("/api/login", "/api/logout", "/api/payments/toss/webhook");
	}

}
