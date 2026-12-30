package com.advayy.backend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryHistoryResponse {
    private int totalDeliveries;
    private double totalEarnings;
    private double totalDistanceKm;
    private List<DeliveryResponse> trips;
}
