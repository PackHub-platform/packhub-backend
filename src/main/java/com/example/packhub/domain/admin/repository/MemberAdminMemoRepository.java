package com.example.packhub.domain.admin.repository;

import com.example.packhub.domain.admin.entity.MemberAdminMemo;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberAdminMemoRepository extends JpaRepository<MemberAdminMemo, Long> {

	Optional<MemberAdminMemo> findByMemberId(Long memberId);
}
