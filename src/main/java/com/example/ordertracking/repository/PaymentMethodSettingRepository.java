package com.example.ordertracking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.example.ordertracking.entity.PaymentMethodSetting;
import java.util.*;

public interface PaymentMethodSettingRepository extends JpaRepository<PaymentMethodSetting, String> {
    Optional<PaymentMethodSetting> findByCode(String code);
}
