package store_management_system.demo.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import store_management_system.demo.dto.request.StockAdjustmentRequest;
import store_management_system.demo.dto.respone.StockMovementResponse;
import store_management_system.demo.entity.Product;
import store_management_system.demo.entity.StockMovement;
import store_management_system.demo.entity.User;
import store_management_system.demo.entity.enums.MovementType;
import store_management_system.demo.exception.BusinessRuleException;
import store_management_system.demo.exception.ResourceNotFoundException;
import store_management_system.demo.repository.ProductRepository;
import store_management_system.demo.repository.StockMovementRepository;
import store_management_system.demo.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class InventoryService {
    private final StockMovementRepository stockMovementRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    @Transactional
    public StockMovementResponse adjustStock(StockAdjustmentRequest request, String userEmail) {
        if (request.movementType() == MovementType.SALE) {
            throw new BusinessRuleException("Use the POS /api/orders endpoint to record sales");
        }

        User staff = userRepository.findByEmailIgnoreCase(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userEmail));

        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + request.productId()));

        int signedChange = (request.movementType() == MovementType.DAMAGE)
                ? -request.quantity()
                : request.quantity();

        int newStock = product.getStockQuantity() + signedChange;
        if (newStock < 0) {
            throw new BusinessRuleException("Cannot deduct " + request.quantity() + " units; only " + product.getStockQuantity() + " in stock");
        }

        product.setStockQuantity(newStock);
        productRepository.save(product);

        StockMovement stockMovement = StockMovement.builder()
                .product(product)
                .performedBy(staff)
                .movementType(request.movementType())
                .quantityChange(signedChange)
                .reason(request.reason())
                .build();

        return toResponse(stockMovementRepository.save(stockMovement));
    }

    @Transactional(readOnly = true)
    public Page<StockMovementResponse> getHistoryByProduct(Long productId, Pageable pageable) {
        return stockMovementRepository.findByProductIdOrderByCreatedAtDesc(productId, pageable)
                .map(this::toResponse);
    }

    private StockMovementResponse toResponse(StockMovement stock) {
        return new StockMovementResponse(
                stock.getId(),
                stock.getProduct().getId(),
                stock.getProduct().getSku(),
                stock.getProduct().getName(),
                stock.getMovementType(),
                stock.getQuantityChange(),
                stock.getReason(),
                stock.getPerformedBy().getEmail(),
                stock.getCreatedAt()
        );
    }
}