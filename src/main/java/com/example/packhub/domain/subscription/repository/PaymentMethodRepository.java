package com.example.packhub.domain.subscription.repository;

import com.example.packhub.domain.subscription.entity.PaymentMethod;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentMethodRepository extends JpaRepository<PaymentMethod, Long> {
}
