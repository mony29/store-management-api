package store_management_system.demo.dto.respone;

import store_management_system.demo.entity.enums.MovementType;

import java.time.Instant;

public record StockMovementResponse(
        Long id,
        Long productId,
        String productSku,
        String productName,
        MovementType movementType,
        Integer quantityChange,
        String reason,
        String performedByEmail,
        Instant createdAt
){}
