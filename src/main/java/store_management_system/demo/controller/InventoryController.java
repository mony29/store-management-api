package store_management_system.demo.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import store_management_system.demo.dto.request.StockAdjustmentRequest;
import store_management_system.demo.dto.respone.StockMovementResponse;
import store_management_system.demo.service.InventoryService;

import java.security.Principal;

@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {
    private final InventoryService inventoryService;

    @PostMapping("/adjust-stock")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public StockMovementResponse adjustStock(@Valid @RequestBody StockAdjustmentRequest request, Principal principal){
        return inventoryService.adjustStock(request, principal.getName());
    }
}
