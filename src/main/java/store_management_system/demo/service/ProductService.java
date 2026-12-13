package store_management_system.demo.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import store_management_system.demo.dto.request.ProductRequest;
import store_management_system.demo.dto.respone.ProductResponse;
import store_management_system.demo.entity.Category;
import store_management_system.demo.entity.Product;
import store_management_system.demo.exception.DuplicateResourceException;
import store_management_system.demo.exception.ResourceNotFoundException;
import store_management_system.demo.repository.CategoryRepository;
import store_management_system.demo.repository.ProductRepository;

@Service
@RequiredArgsConstructor
public class ProductService {
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

        @Transactional
    public ProductResponse create(ProductRequest request) {
        if (productRepository.existsBySkuIgnoreCase(request.sku().trim())) {
            throw new DuplicateResourceException("Product with SKU '" + request.sku() + "' already exists");
        }

        if (request.barcode() != null &&
                request.barcode().isBlank() &&
                productRepository.existsByBarcode(request.barcode().trim())
        ) {
            throw new DuplicateResourceException("Product with barcode '" + request.barcode() + "' already exists");
        }

        Category category = null;
        if (request.categoryId() != null) {
            category = categoryRepository.findById(request.categoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + request.categoryId()));
        }

        Product product = Product.builder()
                .category(category)
                .sku(request.sku().trim().toUpperCase())
                .barcode(request.barcode() != null &&
                        !request.barcode().isBlank()
                        ? request.barcode().trim()
                        : null)
                .name(request.name().trim())
                .description(request.description())
                .unitPrice(request.unitPrice())
                .costPrice(request.costPrice())
                .stockQuantity(request.initialStock() != null
                        ? request.initialStock()
                        : 0)
                .lowStockThreshold(request.lowStockThreshold() != null ? request.lowStockThreshold() : 10)
                .active(true)
                .build();

        return toResponse(productRepository.save(product));
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> getAllActive(Pageable pageable) {
        return productRepository.findByActiveTrue(pageable)
                .map(this::toResponse);
    }

    public ProductResponse getById(Long id) {
        Product product = productRepository.findWithCategoryById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
        return toResponse(product);
    }

    public void deactivate(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
        product.setActive(false); // Soft delete preserves historical order receipts
        productRepository.save(product);
    }

    private ProductResponse toResponse(Product pro) {
        return new ProductResponse(
                pro.getId(),
                pro.getCategory() != null ? pro.getCategory().getId() : null,
                pro.getCategory() != null ? pro.getCategory().getName() : null,
                pro.getSku(),
                pro.getBarcode(),
                pro.getName(),
                pro.getDescription(),
                pro.getUnitPrice(),
                pro.getCostPrice(),
                pro.getStockQuantity(),
                pro.getLowStockThreshold(),
                pro.getStockQuantity() <= pro.getLowStockThreshold(),
                pro.getActive(),
                pro.getCreatedAt(),
                pro.getUpdatedAt()
        );
    }
}
