package com.advayy.backend.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "deleted_profiles")
public class DeletedProfile {
    @Id
    private String id;

    @Indexed
    private String originalUserId;

    private String name;

    @Indexed
    private String email;

    private String phone;

    private UserRole role;

    private String avatar;

    private Address address;

    private long ownedStoresCount;

    private long ordersCount;

    private String deletedBy;

    private String reason;

    private Instant accountCreatedAt;

    @Indexed
    private Instant deletedAt;
}
