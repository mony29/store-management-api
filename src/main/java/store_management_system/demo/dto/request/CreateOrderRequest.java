package store_management_system.demo.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import store_management_system.demo.entity.enums.PaymentMethod;

import java.util.List;

public record CreateOrderRequest(
        @NotNull(message = "Payment method is required (CASH, CARD, KHQR)")
        PaymentMethod paymentMethod,

        @NotEmpty(message = "Order must contain at least one item")
        @Valid
        List<OrderItemRequest> items
) {}