package com.fashionmall.common.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 공통 빈: 비밀번호 해시(bcrypt), 현재 시각(한국 시간, 테스트에서 바꿔 끼울 수 있게) */
@Configuration
@EnableScheduling // 배치마다 따로 끌 수 있으므로 특정 배치에 두지 않음
public class AppConfig {

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	public Clock clock() {
		return Clock.system(ZoneId.of("Asia/Seoul"));
	}

}
