package com.advayy.backend.dto.response;

import com.advayy.backend.model.Address;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JwtResponse {
    private String token;
    @Builder.Default
    private String type = "Bearer";
    private String id;
    private String name;
    private String email;
    private String phone;
    private String role;
    private String avatar;
    private Address address;
    private Double latitude;
    private Double longitude;
    private Double walletBalance;
}
