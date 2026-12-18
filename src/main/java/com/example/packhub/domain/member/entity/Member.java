package com.example.packhub.domain.member.entity;

import com.example.packhub.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicUpdate;

/**
 * 회원. 저장할 때 바뀐 칸만 UPDATE한다(@DynamicUpdate). 행 전체를 쓰면 로그인·프로필 저장·비밀번호 변경·관리자 정지·결제가
 * 동시에 일어날 때 늦게 끝난 요청이 다른 요청이 바꾼 칸(상태·비밀번호·customerKey)을 예전 값으로 되돌린다.
 */
@Entity
@Getter
@DynamicUpdate
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member extends BaseTimeEntity {

	/** 탈퇴한 회원의 이름 자리에 남기는 값. 채팅 상대 이름 등에 그대로 보인다 */
	public static final String WITHDRAWN_NAME = "탈퇴한 회원";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long memberId;

	/** 로그인 ID */
	@Column(nullable = false, length = 255)
	private String email;

	/** BCrypt 해시. 원문 비밀번호는 저장하지 않는다 */
	@Column(nullable = false, length = 255)
	private String password;

	@Column(length = 50)
	private String name;

	/** 하이픈 없는 휴대폰 번호 */
	@Column(nullable = false, length = 20)
	private String phone;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private MemberType memberType;

	/** 토스페이먼츠 구매자 ID(UUID). 첫 결제 요청 때 MemberRepository.assignCustomerKey로 만든다 */
	@Column(length = 64, unique = true)
	private String customerKey;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private Role role;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private MemberStatus status;

	private LocalDateTime emailVerifiedAt;

	private LocalDateTime phoneVerifiedAt;

	private LocalDateTime lastLoginAt;

	private LocalDateTime withdrawnAt;

	/**
	 * 가입. 권한은 항상 USER로 시작하고 관리자는 DB에서 직접 지정한다.
	 *
	 * @param encodedPassword PasswordEncoder로 암호화한 비밀번호
	 */
	public static Member signUp(String email, String encodedPassword, String name, String phone, MemberType memberType) {
		Member member = new Member();
		member.email = email;
		member.password = encodedPassword;
		member.name = name;
		member.phone = phone;
		member.memberType = memberType;
		member.role = Role.USER;
		member.status = MemberStatus.ACTIVE;
		return member;
	}

	/** 비밀번호를 바꾼다 (비밀번호 재설정 2-2, 비밀번호 변경 10-5). 이미 암호화한 값을 받는다 */
	public void changePassword(String encodedPassword) {
		this.password = encodedPassword;
	}

	/** 관리자가 정지(SUSPENDED)하거나 해제(ACTIVE)한다. 바꿔도 되는 상태인지는 MemberModerationService가 검사한다 */
	public void changeStatus(MemberStatus status) {
		this.status = status;
	}

	public void recordLogin(LocalDateTime loggedInAt) {
		this.lastLoginAt = loggedInAt;
	}

	/** 프로필 설정(10-4)에서 이름을 바꾼다. 게시글 연락처·채팅 상대 이름도 이 값을 쓴다 */
	public void changeName(String name) {
		this.name = name;
	}

	/**
	 * 회원 탈퇴(10-6). 행은 남기고(결제·신고 기록이 가리키므로) 상태를 WITHDRAWN으로 바꾼다.
	 * 이름·휴대폰·이메일은 지워서 가리고, 이메일·휴대폰 UNIQUE에 걸리지 않게 회원마다 다른 값으로 바꾼다
	 * (같은 이메일·번호로 바로 다시 가입할 수 있다).
	 */
	public void withdraw(LocalDateTime now) {
		this.status = MemberStatus.WITHDRAWN;
		this.withdrawnAt = now;
		this.name = WITHDRAWN_NAME;
		this.email = "withdrawn_" + memberId + "@withdrawn.packhub";
		this.phone = "withdrawn_" + memberId;
	}
}
