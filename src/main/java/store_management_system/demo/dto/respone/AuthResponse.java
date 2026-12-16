package store_management_system.demo.dto.respone;

import store_management_system.demo.entity.enums.Role;

public record AuthResponse(
        String token,
        String email,
        String fullName,
        Role role
) {}