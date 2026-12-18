package store_management_system.demo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import store_management_system.demo.entity.Order;

public interface OrderRepository extends JpaRepository<Order, Long> {
}
