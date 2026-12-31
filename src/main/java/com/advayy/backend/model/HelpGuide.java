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
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "help_guides")
public class HelpGuide {
    @Id
    private String id;

    @Indexed
    private UserRole targetRole;

    private HelpItemType type;

    private String category;

    private String title;

    private String summary;

    private List<String> steps;

    private String shortcutLabel;

    private String shortcutAction;

    private Integer sortOrder;

    private Boolean active;

    private String createdBy;

    @CreatedDate
    private Instant createdAt;

    @LastModifiedDate
    private Instant updatedAt;
}
