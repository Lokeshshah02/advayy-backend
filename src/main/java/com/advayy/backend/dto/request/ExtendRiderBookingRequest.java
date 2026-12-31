package com.advayy.backend.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ExtendRiderBookingRequest {
    @NotNull(message = "Extra hours is required")
    @Min(value = 1, message = "Minimum extension is 1 hour")
    @Max(value = 4, message = "Maximum extension per action is 4 hours")
    private Integer extraHours;
}
