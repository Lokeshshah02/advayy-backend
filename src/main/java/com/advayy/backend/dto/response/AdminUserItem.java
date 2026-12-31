package com.advayy.backend.dto.response;

import com.advayy.backend.model.Address;
import com.advayy.backend.model.UserRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminUserItem {
    private String id;
    private String name;
    private String email;
    private String phone;
    private UserRole role;
    private String avatar;
    private Address address;
    private Double latitude;
    private Double longitude;
    private long ownedStoresCount;
    private long ordersCount;
    private Double walletBalance;
    private Instant createdAt;
}
