package com.advayy.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateProfileRequest {
    @NotBlank(message = "Name is required.")
    @Size(min = 2, max = 100, message = "Name must be between 2 and 100 characters.")
    private String name;

    private String avatar;

    @Size(max = 20, message = "Phone number must be 20 characters or fewer.")
    private String phone;

    private Double latitude;

    private Double longitude;
}
