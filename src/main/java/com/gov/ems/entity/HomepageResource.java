package com.gov.ems.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Entity @Table(name = "homepage_resource") @Getter @Setter
public class HomepageResource {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, length = 30) private String category = "QUICK_LINK";
    @Column(nullable = false, length = 180) private String title;
    @Column(length = 600) private String description;
    @Column(length = 1500) private String url;
    @Column(name = "logo_path", length = 255) private String logoPath;
    @Column(name = "logo_name", length = 255) private String logoName;
    @Column(name = "document_name", length = 255) private String documentName;
    @Column(name = "document_path", length = 255) private String documentPath;
    @Column(name = "display_order", nullable = false) private Integer displayOrder = 0;
    @Column(nullable = false) private boolean active = true;
    @Column(name = "created_at", nullable = false) private LocalDateTime createdAt;
    @Column(name = "updated_at", nullable = false) private LocalDateTime updatedAt;
    @PrePersist void insertDates() { createdAt = LocalDateTime.now(); updatedAt = createdAt; }
    @PreUpdate void updateDate() { updatedAt = LocalDateTime.now(); }
}
