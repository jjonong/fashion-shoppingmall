package com.fashionmall.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.admin.service.AdminLoginService;
import com.fashionmall.brand.service.PartnerLoginService;
import com.fashionmall.common.security.DecoyPassword;
import com.fashionmall.member.dto.LoginRequest;
import com.fashionmall.member.service.MemberLoginService;
import com.fashionmall.order.service.GuestOrderService;

/** 없는 아이디·주문도 비밀번호 비교를 한 번 함 (응답 시간으로 있는지 알 수 없게) */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class DecoyPasswordTest {

	@MockitoSpyBean
	PasswordEncoder encoder;
	@MockitoSpyBean
	DecoyPassword decoy;
	@Autowired
	AdminLoginService adminLogin;
	@Autowired
	MemberLoginService memberLogin;
	@Autowired
	PartnerLoginService partnerLogin;
	@Autowired
	GuestOrderService guestOrders;

	private void once(Runnable r) {
		clearInvocations(encoder);
		r.run();
		verify(encoder, times(1)).matches(eq("wrong!2026"), any());
	}

	@Test
	void 운영자도_없는_계정과_일반_계정의_오류와_비교_횟수가_같다() {
		for (String id : new String[] { "nobody99", "admin01" }) {
			clearInvocations(decoy);
			once(() -> assertThat(adminLogin.checkPassword(id, "wrong!2026", "198.51.100.7", "JUnit").result())
					.isEqualTo(AdminLoginService.Result.WRONG));
			verify(decoy, times(id.equals("nobody99") ? 1 : 0)).compare("wrong!2026");
		}
	}

	@Test
	void 있든_없든_비밀번호를_한_번_비교한다() {
		for (String id : new String[] { "nobody99", "olduser9", "doha90" }) { // 없음, 탈퇴, 있음
			once(() -> memberLogin.login(new LoginRequest(id, "wrong!2026", "PC_WEB", "198.51.100.7", "JUnit")));
		}
		for (String id : new String[] { "nobody99", "an_admin" }) {
			once(() -> partnerLogin.checkPassword(id, "wrong!2026", "198.51.100.7", "JUnit"));
		}
		for (String no : new String[] { "20991231000001", "20261128000001", "20261125000001" }) { // 없음, 비회원 주문, 회원 주문
			once(() -> assertThat(guestOrders.matches(no, "wrong!2026")).isFalse());
		}
	}
}
