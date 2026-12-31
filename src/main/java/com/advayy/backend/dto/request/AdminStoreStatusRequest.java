package com.advayy.backend.dto.request;

import lombok.Data;

@Data
public class AdminStoreStatusRequest {
    private Boolean open;
    private Integer pauseMinutes;
    private Boolean verified;
}
