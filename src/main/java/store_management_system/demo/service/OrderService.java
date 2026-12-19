package store_management_system.demo.service;

import lombok.AllArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import store_management_system.demo.dto.request.CreateOrderRequest;
import store_management_system.demo.dto.request.OrderItemRequest;
import store_management_system.demo.dto.respone.OrderItemResponse;
import store_management_system.demo.dto.respone.OrderResponse;
import store_management_system.demo.entity.*;
import store_management_system.demo.entity.enums.MovementType;
import store_management_system.demo.entity.enums.OrderStatus;
import store_management_system.demo.exception.BusinessRuleException;
import store_management_system.demo.exception.ResourceNotFoundException;
import store_management_system.demo.repository.OrderRepository;
import store_management_system.demo.repository.ProductRepository;
import store_management_system.demo.repository.StockMovementRepository;
import store_management_system.demo.repository.UserRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Identify who is making the request from JWT (@AuthenticationPrincipal)
 * Validate stock availability, deduct inventory, snapshot price,
 * and write immutable stock-movement audit record - all inside a single @Transactional boundary
 * Fetch paginated orders and their line items without triggering the N+1 query problem using @EntityGraph
 */

@Service
@AllArgsConstructor
public class OrderService {
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final StockMovementRepository stockMovementRepository;
    private final OrderRepository orderRepository;

    @Transactional
    public OrderResponse checkout(CreateOrderRequest request, String cashierEmail) {
        User cashier = userRepository.findByEmailIgnoreCase(cashierEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Cashier not found: " + cashierEmail));

        String orderNumber = "ORD-" + Instant.now().toEpochMilli() + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();

        Order order = Order.builder()
                .orderNumber(orderNumber)
                .cashier(cashier)
                .paymentMethod(request.paymentMethod())
                .status(OrderStatus.COMPLETED)
                .totalAmount(BigDecimal.ZERO)
                .build();

        BigDecimal totalAmount = BigDecimal.ZERO;

        for (OrderItemRequest itemReq : request.items()) {
            Product product = productRepository.findById(itemReq.productId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + itemReq.productId()));
            if (!product.getActive()) {
                throw new BusinessRuleException("Product '" + product.getName() + "' is inactive and cannot be sold");
            }
            if (product.getStockQuantity() < itemReq.quantity()) {
                throw new BusinessRuleException("Insufficient stock for '" + product.getName() + "'. Available: " + product.getStockQuantity());
            }

            // 1. Deduct stock
            product.setStockQuantity(product.getStockQuantity() - itemReq.quantity());
            productRepository.save(product);

            // 2. Snapshot current unitPrice into OrderItem
            BigDecimal subtotal = product.getUnitPrice().multiply(BigDecimal.valueOf(itemReq.quantity()));
            OrderItem orderItem = OrderItem.builder()
                    .product(product)
                    .quantity(itemReq.quantity())
                    .unitPrice(product.getUnitPrice())
                    .subtotal(subtotal)
                    .build();
            order.addItem(orderItem);
            totalAmount = totalAmount.add(subtotal);

            // 3. Write immutable stock movement audit entry
            StockMovement movement = StockMovement.builder()
                    .product(product)
                    .performedBy(cashier)
                    .movementType(MovementType.SALE)
                    .quantityChange(-itemReq.quantity())
                    .reason("POS Sale: " + orderNumber)
                    .build();
            stockMovementRepository.save(movement);
        }

        order.setTotalAmount(totalAmount);
        Order saveOrder = orderRepository.save(order);
        return toDetailResponse(saveOrder);
    }

    @Transactional(readOnly = true)
    public Page<OrderResponse> getAll(Pageable pageable) {
        return orderRepository.findAllBy(pageable)
                .map(orderRes -> new OrderResponse(
                        orderRes.getId(),
                        orderRes.getOrderNumber(),
                        orderRes.getCashier().getFullName(),
                        orderRes.getTotalAmount(),
                        orderRes.getPaymentMethod(),
                        orderRes.getStatus(),
                        List.of(),
                        orderRes.getCreatedAt()
                ));
    }

    @Transactional(readOnly = true)
    public OrderResponse getById(Long id) {
        Order order = orderRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));
        return toDetailResponse(order);
    }

    private OrderResponse toDetailResponse(Order order) {
        List<OrderItemResponse> itemResponses = order.getItems().stream()
                .map(i -> new OrderItemResponse(
                        i.getProduct().getId(),
                        i.getProduct().getSku(),
                        i.getProduct().getName(),
                        i.getQuantity(),
                        i.getUnitPrice(),
                        i.getSubtotal()
                )).toList();

        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getCashier().getFullName(),
                order.getTotalAmount(),
                order.getPaymentMethod(),
                order.getStatus(),
                itemResponses,
                order.getCreatedAt()
        );
    }
}
