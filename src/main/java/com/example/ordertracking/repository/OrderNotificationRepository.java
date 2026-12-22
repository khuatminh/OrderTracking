package com.example.ordertracking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.example.ordertracking.entity.OrderNotification;
import java.util.*;

public interface OrderNotificationRepository extends JpaRepository<OrderNotification, String> {
}
