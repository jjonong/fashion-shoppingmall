package com.fashionmall.benefit.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.benefit.domain.MemberPointHistory;
import com.fashionmall.benefit.mapper.MemberPointMapper;

/**
 * 포인트 적립·사용·환원 (혜택 · 포인트). 잔액(회원 포인트)과 내역 1행을 같은 트랜잭션에서 바꾼다.
 * <ul>
 * <li>사용: 잔액이 모자라면 실패(조건부 UPDATE). 적립 행의 남은 포인트를 만료 빠른 것부터 줄임
 * <li>환원(사용 취소): 쓴 적이 있는 적립 행의 남은 포인트를 만료 늦은 것부터 다시 채움(이미 만료된 적립분은 채우지 않음)
 * <li>적립: 유효기간 1년
 * </ul>
 * 호출하는 쪽 트랜잭션 안에서만 부른다(주문 생성·주문 취소·가입).
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class PointService {

	public static final String USE = "USE";
	public static final String USE_CANCEL = "USE_CANCEL";
	public static final String EARN_EVENT = "EARN_EVENT";
	public static final String EARN_ORDER = "EARN_ORDER";
	public static final String EARN_REVIEW = "EARN_REVIEW";
	public static final String EARN_CANCEL = "EARN_CANCEL";
	public static final String EXPIRE = "EXPIRE";
	public static final String ADMIN = "ADMIN";

	/** 적립 회수가 구매 적립분인지 리뷰 적립분인지는 이 사유로 구분 (한 주문 상세에 둘 다 있을 수 있음) */
	static final String CANCEL_ORDER_REASON = "반품으로 구매 적립 회수";
	static final String CANCEL_REVIEW_REASON = "리뷰를 지워 리뷰 적립 회수";

	private final MemberPointMapper pointMapper;

	public PointService(MemberPointMapper pointMapper) {
		this.pointMapper = pointMapper;
	}

	/** 지금 잔액 (회원 포인트 행이 없으면 0) */
	@Transactional(propagation = Propagation.SUPPORTS, readOnly = true)
	public int balance(String memberId) {
		var p = pointMapper.findById(memberId);
		return p == null ? 0 : p.getPointBalance();
	}

	/** 주문에 사용 (잔액이 모자라면 PointException) */
	public void use(String memberId, int amount, String orderNo, LocalDateTime now) {
		if (amount <= 0) {
			return;
		}
		expire(memberId, now); // 배치가 아직 소멸시키지 않은 지난 포인트를 쓰지 못하게
		if (pointMapper.addBalance(memberId, -amount, memberId) == 0) {
			throw new PointException("포인트가 모자랍니다. 보유 포인트를 확인해 주세요.");
		}
		int left = amount;
		for (MemberPointHistory e : pointMapper.lockEarnRowsToUse(memberId, now)) {
			if (left == 0) {
				break;
			}
			int take = Math.min(left, e.getRemainingPoint());
			pointMapper.updateRemaining(memberId, e.getHistoryNo(), e.getRemainingPoint() - take, memberId);
			left -= take;
		}
		insert(memberId, USE, -amount, null, null, orderNo, null, null, memberId);
	}

	/** 사용 취소(환원): 결제 실패·주문 취소 */
	public void restore(String memberId, int amount, String orderNo, String reason, String actor, LocalDateTime now) {
		if (amount <= 0) {
			return;
		}
		pointMapper.addBalance(memberId, amount, actor);
		int left = amount;
		for (MemberPointHistory e : pointMapper.lockEarnRowsToRestore(memberId, now)) {
			if (left == 0) {
				break;
			}
			int room = e.getChangePoint() - e.getRemainingPoint();
			int put = Math.min(left, room);
			pointMapper.updateRemaining(memberId, e.getHistoryNo(), e.getRemainingPoint() + put, actor);
			left -= put;
		}
		// 남은 left(이미 만료된 적립분에서 쓴 포인트)는 잔액에만 돌아감: 새 적립 행은 만들지 않음(사용 취소는 적립이 아님)
		insert(memberId, USE_CANCEL, amount, null, null, orderNo, null, reason, actor);
	}

	/** 이벤트 적립 (유효기간 1년) */
	public void earnEvent(String memberId, int amount, String reason, String actor, LocalDateTime now) {
		if (amount <= 0) {
			return;
		}
		pointMapper.addBalance(memberId, amount, actor);
		insert(memberId, EARN_EVENT, amount, amount, now.plusYears(1), null, null, reason, actor);
	}

	/** 구매 적립: 구매 확정 때 주문 상세의 적립 예정 포인트를 지급 (적립 후 1년) */
	public void earnOrder(String memberId, int amount, String orderNo, int itemNo, String actor, LocalDateTime now) {
		if (amount <= 0) {
			return;
		}
		pointMapper.addBalance(memberId, amount, actor);
		insert(memberId, EARN_ORDER, amount, amount, now.plusYears(1), orderNo, itemNo, "구매 확정 적립", actor);
	}

	/** 리뷰 적립 (적립 후 1년) */
	public void earnReview(String memberId, int amount, String orderNo, int itemNo, String reason, LocalDateTime now) {
		if (amount <= 0) {
			return;
		}
		pointMapper.addBalance(memberId, amount, "SYSTEM");
		insert(memberId, EARN_REVIEW, amount, amount, now.plusYears(1), orderNo, itemNo, reason, "SYSTEM");
	}

	/**
	 * 소멸: 만료일시가 지난 적립분에 남은 포인트를 없앰 (배치, 그리고 포인트를 쓰기 직전).
	 *
	 * @return 소멸한 포인트
	 */
	public int expire(String memberId, LocalDateTime now) {
		Integer balance = pointMapper.lockBalance(memberId);
		int total = 0;
		for (MemberPointHistory e : pointMapper.lockExpiredRows(memberId, now)) {
			pointMapper.updateRemaining(memberId, e.getHistoryNo(), 0, "SYSTEM");
			total += e.getRemainingPoint();
		}
		int take = Math.min(total, balance == null ? 0 : balance);
		if (take > 0) {
			pointMapper.addBalance(memberId, -take, "SYSTEM");
			insert(memberId, EXPIRE, -take, null, null, null, null, "유효기간 1년이 지나 소멸", "SYSTEM");
		}
		return take;
	}

	/** 운영자 지급 (적립 후 1년). 보상이라 등급 산정의 활동포인트(이벤트 적립)에는 들어가지 않게 변경 유형을 따로 둠 */
	public void giveByAdmin(String memberId, int amount, String reason, String actor, LocalDateTime now) {
		pointMapper.addBalance(memberId, amount, actor);
		insert(memberId, ADMIN, amount, amount, now.plusYears(1), null, null, reason, actor);
	}

	/** 운영자 회수: 보유 포인트까지만. 운영자가 준 포인트 가운데 가장 최근 것부터, 모자라면 만료 빠른 적립분에서 줄임 */
	public void takeByAdmin(String memberId, int amount, String reason, String actor, LocalDateTime now) {
		expire(memberId, now);
		if (pointMapper.addBalance(memberId, -amount, actor) == 0) {
			throw new PointException("보유 포인트(" + String.format("%,d", balance(memberId)) + "P)보다 많이 회수할 수 없습니다.");
		}
		List<MemberPointHistory> rows = new ArrayList<>(pointMapper.lockEarnRowsToUse(memberId, now));
		rows.sort(Comparator.comparingInt((MemberPointHistory e) -> ADMIN.equals(e.getChangeType()) ? -e.getHistoryNo() : 0)); // 안정 정렬
		cut(memberId, rows, amount, actor);
		insert(memberId, ADMIN, -amount, null, null, null, null, reason, actor);
	}

	/** 같은 운영자가 1분 안에 같은 회원에게 같은 포인트를 같은 사유로 처리했는지 (두 번 눌림·재전송 방지) */
	@Transactional(propagation = Propagation.SUPPORTS, readOnly = true)
	public boolean justAdjusted(String memberId, int change, String reason, String actor) {
		return pointMapper.countRecentAdmin(memberId, change, reason, actor) > 0;
	}

	/** 리뷰를 지우면 그 리뷰로 적립한 포인트를 되돌림 (이미 써서 모자라면 남은 만큼만) */
	public int cancelReview(String memberId, String orderNo, int itemNo, LocalDateTime now) {
		return takeBack(memberId, Integer.MAX_VALUE, orderNo, itemNo, EARN_REVIEW, CANCEL_REVIEW_REASON, memberId, now);
	}

	/**
	 * 적립 회수: 구매 확정한 상품을 반품하면 그 주문 상세로 적립한 포인트를 되돌림. 이미 써서 잔액이 모자라면 남은 만큼만(현금으로 받지 않음).
	 * 그 적립분에 남은 포인트부터, 모자라면 만료 빠른 적립분에서 줄임.
	 *
	 * @return 회수한 포인트
	 */
	public int cancelEarn(String memberId, int amount, String orderNo, int itemNo, String actor, LocalDateTime now) {
		return takeBack(memberId, amount, orderNo, itemNo, EARN_ORDER, CANCEL_ORDER_REASON, actor, now);
	}

	private int takeBack(String memberId, int amount, String orderNo, int itemNo, String earnType, String reason, String actor,
			LocalDateTime now) {
		if (amount <= 0) {
			return 0;
		}
		Integer balance = pointMapper.lockBalance(memberId);
		int take = Math.min(Math.min(amount, balance == null ? 0 : balance), pointMapper.sumEarned(memberId, orderNo, itemNo, earnType, reason));
		if (take <= 0) {
			return 0;
		}
		pointMapper.addBalance(memberId, -take, actor);
		List<MemberPointHistory> rows = new ArrayList<>(pointMapper.lockEarnRowsToUse(memberId, now));
		rows.sort(Comparator.comparing((MemberPointHistory e) -> !(earnType.equals(e.getChangeType()) && orderNo.equals(e.getOrderNo())
				&& Integer.valueOf(itemNo).equals(e.getItemNo())))); // 안정 정렬: 나머지는 만료 빠른 순 그대로
		cut(memberId, rows, take, actor);
		insert(memberId, EARN_CANCEL, -take, null, null, orderNo, itemNo, reason, actor);
		return take;
	}

	/** 적립 행의 남은 포인트를 앞 행부터 줄임 */
	private void cut(String memberId, List<MemberPointHistory> rows, int amount, String actor) {
		int left = amount;
		for (MemberPointHistory e : rows) {
			if (left == 0) {
				break;
			}
			int cut = Math.min(left, e.getRemainingPoint());
			pointMapper.updateRemaining(memberId, e.getHistoryNo(), e.getRemainingPoint() - cut, actor);
			left -= cut;
		}
	}

	private void insert(String memberId, String type, int change, Integer remaining, LocalDateTime expiresAt, String orderNo,
			Integer itemNo, String reason, String actor) {
		MemberPointHistory h = new MemberPointHistory();
		h.setMemberId(memberId);
		h.setHistoryNo(pointMapper.nextHistoryNo(memberId));
		h.setChangeType(type);
		h.setChangePoint(change);
		h.setAfterPointBalance(pointMapper.findById(memberId).getPointBalance());
		h.setRemainingPoint(remaining);
		h.setExpiresAt(expiresAt);
		h.setOrderNo(orderNo);
		h.setItemNo(itemNo);
		h.setReason(reason);
		h.setCreatedBy(actor);
		h.setUpdatedBy(actor);
		pointMapper.insertHistory(h);
	}

}
