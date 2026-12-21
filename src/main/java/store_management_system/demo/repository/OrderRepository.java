package store_management_system.demo.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import store_management_system.demo.entity.Order;

import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    /**
     * When I tried an incorrected path e.g. @EntityGraph(attributePaths = {"cashierId"})
     * Then Error --> ...[dispatcherServlet] : Servlet.service() for servlet [dispatcherServlet] in context with path []
     * throw exception [Request processing failed: ***.InvalidDataAccessApiUsageException: Unable to locate Attribute
     * with the given name [cashierId] on this ManagedType [***.entity.Order] with root cause *** ]
     */
    @EntityGraph(attributePaths = {"cashier"})
    Page<Order> findAllBy(Pageable pageable);

    @EntityGraph(attributePaths = {"cashier", "items", "items.product"})
    Optional<Order> findWithDetailsById(Long id);
}