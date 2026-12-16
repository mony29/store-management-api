package store_management_system.demo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import store_management_system.demo.entity.User;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
}