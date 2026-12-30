package com.fashionmall.admin.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.admin.dto.AdminCouponView;
import com.fashionmall.admin.web.AdminPrincipal;
import com.fashionmall.benefit.service.BenefitService;
import com.fashionmall.benefit.service.PointException;
import com.fashionmall.benefit.service.PointService;
import com.fashionmall.member.domain.MemberAccount;
import com.fashionmall.member.mapper.MemberInfoMapper;

/** 운영자 포인트 지급·회수. 포인트 내역에 변경 유형 '운영자 조정'과 사유(고객에게 보임)로 남고, 회원마다 접속 기록도 남는다 */
@Service
public class AdminPointService {

	static final int MAX_MEMBERS = 100;
	/** 한 번에 한 사람에게 줄 수 있는 포인트 (0을 하나 더 넣는 실수를 막음) */
	static final int MAX_GIVE = 100_000;

	private final PointService pointService;
	private final BenefitService benefitService;
	private final MemberInfoMapper memberMapper;
	private final AdminLoginService loginService;
	private final Clock clock;

	public AdminPointService(PointService pointService, BenefitService benefitService, MemberInfoMapper memberMapper, AdminLoginService loginService,
			Clock clock) {
		this.pointService = pointService;
		this.benefitService = benefitService;
		this.memberMapper = memberMapper;
		this.loginService = loginService;
		this.clock = clock;
	}

	public record MemberPoints(String memberId, String status, BenefitService.PointPage points) {
	}

	/** 한 회원의 잔액과 내역 (여는 것이 기록으로 남음) */
	@Transactional
	public MemberPoints view(AdminPrincipal me, String memberId, int page) {
		MemberAccount m = member(memberId);
		if (page <= 1) {
			loginService.logAccess(me, "VIEW", m.getMemberId(), null, "포인트 내역 조회");
		}
		return new MemberPoints(m.getMemberId(), m.getStatus(), benefitService.points(m.getMemberId(), page));
	}

	/** 여러 회원에게 같은 포인트를 지급. 줄 수 없는 회원은 건너뛰고 이유를 돌려줌 */
	@Transactional
	public AdminCouponView.Given give(AdminPrincipal me, List<String> memberIds, Integer amount, String reason) {
		String why = AdminAccountService.text(reason, 150, "지급 사유");
		if (amount == null || amount < 1 || amount > MAX_GIVE) {
			throw new AdminException("지급할 포인트는 1~" + won(MAX_GIVE) + "P로 입력해 주십시오.");
		}
		Set<String> ids = new TreeSet<>(); // 늘 같은 순서로 잠금
		for (String id : memberIds == null ? List.<String>of() : memberIds) {
			if (id != null && !id.isBlank()) {
				ids.add(id.strip().toLowerCase());
			}
		}
		if (ids.isEmpty() || ids.size() > MAX_MEMBERS) {
			throw new AdminException("회원 아이디를 1~" + MAX_MEMBERS + "명까지 입력해 주십시오.");
		}
		Map<String, MemberAccount> members = new LinkedHashMap<>();
		ids.forEach(id -> members.put(id, memberMapper.lockAccount(id)));
		LocalDateTime now = now();
		List<AdminCouponView.Failed> failed = new ArrayList<>();
		members.forEach((id, m) -> {
			String problem = m == null || "WITHDRAWN".equals(m.getStatus()) ? "등록되지 않은 회원입니다."
					: !"ACTIVE".equals(m.getStatus()) ? "이용 중인 회원이 아닙니다."
					: pointService.justAdjusted(m.getMemberId(), amount, why, me.actor()) ? "동일한 내용으로 이미 지급했습니다. 추가 지급은 1분 후에 가능합니다." : null;
			if (problem != null) {
				failed.add(new AdminCouponView.Failed(id, problem));
				return;
			}
			pointService.giveByAdmin(m.getMemberId(), amount, why, me.actor(), now);
			loginService.logAccess(me, "UPDATE", m.getMemberId(), null, "포인트 지급 " + won(amount) + "P. 사유: " + why);
		});
		int count = ids.size() - failed.size();
		return new AdminCouponView.Given(count, failed, count + "명에게 " + won(amount) + "P씩 지급했습니다."
				+ (failed.isEmpty() ? "" : " " + failed.size() + "명은 지급하지 못했습니다."));
	}

	/** 한 회원의 보유 포인트에서 회수 */
	@Transactional
	public String take(AdminPrincipal me, String memberId, Integer amount, String reason) {
		String why = AdminAccountService.text(reason, 150, "회수 사유");
		if (amount == null || amount < 1) {
			throw new AdminException("회수할 포인트를 1P 이상 입력해 주십시오.");
		}
		String id = member(memberId).getMemberId();
		if (pointService.justAdjusted(id, -amount, why, me.actor())) {
			throw new AdminException("동일한 내용으로 이미 회수했습니다. 추가 회수는 1분 후에 가능합니다.");
		}
		try {
			pointService.takeByAdmin(id, amount, why, me.actor(), now());
		} catch (PointException e) {
			throw new AdminException(e.getMessage());
		}
		loginService.logAccess(me, "UPDATE", id, null, "포인트 회수 " + won(amount) + "P. 사유: " + why);
		return id + " 회원의 " + won(amount) + "P를 회수했습니다.";
	}

	/** 탈퇴하지 않은 회원 (행을 잠금) */
	private MemberAccount member(String memberId) {
		MemberAccount m = memberMapper.lockAccount(AdminAccountService.text(memberId, 20, "회원 아이디").toLowerCase());
		if (m == null || "WITHDRAWN".equals(m.getStatus())) {
			throw new AdminException("등록되지 않은 회원입니다. 아이디 전체를 정확히 입력해 주십시오.");
		}
		return m;
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	private static String won(int n) {
		return String.format("%,d", n);
	}
}
