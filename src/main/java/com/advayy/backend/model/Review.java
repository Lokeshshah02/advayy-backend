package com.advayy.backend.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "reviews")
public class Review {
    @Id
    private String id;

    @Indexed(unique = true)
    private String orderId;

    @Indexed
    private String storeId;

    @Indexed
    private String userId;

    private String userName;

    private Integer rating;

    private String comment;

    @CreatedDate
    private Instant createdAt;
}
