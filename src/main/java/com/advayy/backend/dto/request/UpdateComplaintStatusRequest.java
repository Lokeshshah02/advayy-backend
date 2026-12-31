package com.advayy.backend.dto.request;

import com.advayy.backend.model.ComplaintPriority;
import com.advayy.backend.model.ComplaintStatus;
import lombok.Data;

@Data
public class UpdateComplaintStatusRequest {
    private ComplaintStatus status;
    private ComplaintPriority priority;
    private String adminNote;
    private Double creditAmount;
}
