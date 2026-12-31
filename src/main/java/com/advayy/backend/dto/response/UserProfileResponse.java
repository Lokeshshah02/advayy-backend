package com.advayy.backend.dto.response;

import com.advayy.backend.model.Address;
import com.advayy.backend.model.UserRole;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserProfileResponse {
    private String id;
    private String name;
    private String email;
    private String phone;
    private UserRole role;
    private String avatar;
    private Address address;
    private Double latitude;
    private Double longitude;
    private Double walletBalance;
}
