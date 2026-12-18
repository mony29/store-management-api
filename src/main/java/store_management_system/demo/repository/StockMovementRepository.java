package store_management_system.demo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import store_management_system.demo.entity.StockMovement;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {
}
