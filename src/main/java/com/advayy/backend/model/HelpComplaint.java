package com.advayy.backend.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "help_tickets")
public class HelpComplaint {
    @Id
    private String id;

    @Indexed(unique = true)
    private String ticketNumber;

    @Indexed
    private String userId;

    private String userName;

    private String userEmail;

    private String userPhone;

    private UserRole userRole;

    private ComplaintCategory category;

    private ComplaintPriority priority;

    private String subject;

    private String description;

    private String relatedOrderId;

    private String relatedStoreId;

    @Indexed
    private ComplaintStatus status;

    private String adminNote;

    private String resolvedBy;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;

    private Instant resolvedAt;
}
