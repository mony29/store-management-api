package store_management_system.demo.dto.request;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record ProductRequest(
        Long categoryId,

        @NotBlank(message = "SKU is required")
        @Size(max = 50, message = "SKU must not exceed 50 characters")
        String sku,

        @Size(max = 100, message = "Barcode must not exceed 100 characters")
        String barcode,

        @NotBlank(message = "Product name is required")
        @Size(max = 150, message = "Product name must not exceed 150 characters")
        String name,

        String description,

        @NotNull(message = "Unit price is required")
        @DecimalMin(value = "0.00", message = "Unit price must be greater than or equal to 0")
        BigDecimal unitPrice,

        @NotNull(message = "Cost price is required")
        @DecimalMin(value = "0.00", message = "Cost price must be greater than or equal to 0")
        BigDecimal costPrice,

        @Min(value = 0, message = "Initial stock cannot be negative")
        Integer initialStock,

        @Min(value = 0, message = "Low stock threshold cannot be negative")
        Integer lowStockThreshold
) {}