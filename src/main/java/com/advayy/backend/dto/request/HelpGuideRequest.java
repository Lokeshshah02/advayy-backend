package com.advayy.backend.dto.request;

import com.advayy.backend.model.HelpItemType;
import com.advayy.backend.model.UserRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class HelpGuideRequest {
    @NotNull(message = "Target role is required")
    private UserRole targetRole;

    private HelpItemType type;

    private String category;

    @NotBlank(message = "Title is required")
    @Size(max = 120, message = "Title must not exceed 120 characters")
    private String title;

    @NotBlank(message = "Summary is required")
    @Size(max = 500, message = "Summary must not exceed 500 characters")
    private String summary;

    private List<String> steps;

    private String shortcutLabel;

    private String shortcutAction;

    private Integer sortOrder;

    private Boolean active;
}
