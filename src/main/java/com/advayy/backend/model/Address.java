package com.advayy.backend.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Address {
    private String id;
    private String label;
    private String line1;
    private String line2;
    private String city;
    private String state;
    private String country;
    private String pincode;
    private String deliveryNote;
}
