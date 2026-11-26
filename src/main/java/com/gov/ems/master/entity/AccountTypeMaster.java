package com.gov.ems.master.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name="account_type_master")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AccountTypeMaster {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false, unique=true, length=50) private String code;
    @Column(nullable=false, unique=true, length=100) private String name;
    @Column(name="role_code", nullable=false, unique=true, length=50) private String roleCode;
    @Column(name="display_order", nullable=false) @Builder.Default private Integer displayOrder=0;
    @Column(nullable=false) @Builder.Default private boolean active=true;
    @Column(name="created_at", nullable=false, updatable=false) private LocalDateTime createdAt;
    @Column(name="updated_at", nullable=false) private LocalDateTime updatedAt;
    @PrePersist void prePersist(){ if(createdAt==null) createdAt=LocalDateTime.now(); if(updatedAt==null) updatedAt=createdAt; }
    @PreUpdate void preUpdate(){ updatedAt=LocalDateTime.now(); }
}
