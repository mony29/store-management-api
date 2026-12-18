package store_management_system.demo.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import store_management_system.demo.dto.request.CreateOrderRequest;
import store_management_system.demo.dto.respone.OrderResponse;
import store_management_system.demo.service.OrderService;

import java.security.Principal;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {
    private final OrderService orderService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'CASHIER')")
    public OrderResponse createOrder(@Valid @RequestBody CreateOrderRequest request, Principal principal){
        return  orderService.checkout(request, principal.getName());
    }
}
