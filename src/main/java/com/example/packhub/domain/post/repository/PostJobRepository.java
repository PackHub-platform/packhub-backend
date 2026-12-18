package com.example.packhub.domain.post.repository;

import com.example.packhub.domain.post.entity.PostJob;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PostJobRepository extends JpaRepository<PostJob, Long> {
}
