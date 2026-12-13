package store_management_system.demo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import store_management_system.demo.entity.Category;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    boolean existsByNameIgnoreCase(String name);
}
