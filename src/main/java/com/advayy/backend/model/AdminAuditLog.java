package com.advayy.backend.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "admin_audit_logs")
public class AdminAuditLog {
    @Id
    private String id;

    private String actorId;

    private String actorEmail;

    private String action;

    private String targetType;

    private String targetId;

    private String details;

    @CreatedDate
    private Instant createdAt;
}
