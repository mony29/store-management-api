package store_management_system.demo.dto.respone;

import store_management_system.demo.entity.enums.OrderStatus;
import store_management_system.demo.entity.enums.PaymentMethod;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long id,
        String orderNumber,
        String cashierName,
        BigDecimal totalAmount,
        PaymentMethod paymentMethod,
        OrderStatus status,
        List<OrderItemResponse> items,
        Instant createdAt
) {}
