package com.advayy.backend.dto.request;

import com.advayy.backend.model.RiderBookingStatus;
import lombok.Data;

@Data
public class UpdateRiderBookingStatusRequest {
    private RiderBookingStatus status;
    private String checkInCode;
    private Integer bulkOrdersDispatched;
}
