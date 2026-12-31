package com.advayy.backend.dto.request;

import com.advayy.backend.model.PaymentMethod;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.Instant;

@Data
public class CreateRiderBookingRequest {
    @NotBlank(message = "Store ID is required")
    private String storeId;

    @NotNull(message = "Duration in hours is required")
    @Min(value = 1, message = "Minimum booking duration is 1 hour")
    @Max(value = 8, message = "Maximum booking duration is 8 hours")
    private Integer durationHours;

    private Instant scheduledStartAt;

    @Min(value = 1, message = "Estimated bulk orders must be at least 1")
    private Integer estimatedBulkOrders;

    private String vehiclePreference;

    private PaymentMethod paymentMethod;

    private String shiftNotes;
}
