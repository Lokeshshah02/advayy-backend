package com.advayy.backend.dto.request;

import com.advayy.backend.model.ComplaintCategory;
import com.advayy.backend.model.ComplaintPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class HelpComplaintRequest {
    private ComplaintCategory category;

    private ComplaintPriority priority;

    @NotBlank(message = "Complaint subject is required")
    @Size(max = 160, message = "Subject must not exceed 160 characters")
    private String subject;

    @NotBlank(message = "Complaint description is required")
    @Size(max = 2000, message = "Description must not exceed 2000 characters")
    private String description;

    private String relatedOrderId;

    private String relatedStoreId;
}
