package store_management_system.demo.dto.respone;

import java.math.BigDecimal;
import java.time.Instant;

public record ProductResponse(
        Long id,
        Long categoryId,
        String categoryName,
        String sku,
        String barcode,
        String name,
        String description,
        BigDecimal unitPrice,
        BigDecimal costPrice,
        Integer stockQuantity,
        Integer lowStockThreshold,
        boolean lowStock,
        Boolean active,
        Instant createdAt,
        Instant updatedAt
) {}