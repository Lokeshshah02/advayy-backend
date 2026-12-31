package com.advayy.backend.dto.request;

import com.advayy.backend.model.UserRole;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AdminUserRoleRequest {
    @NotNull(message = "Role is required")
    private UserRole role;
}
