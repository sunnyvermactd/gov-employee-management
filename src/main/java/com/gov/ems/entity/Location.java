package com.gov.ems.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity @Table(name="locations", indexes={@Index(name="idx_location_parent", columnList="parent_location_id")})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Location {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="location_code", nullable=false, unique=true, length=50) private String locationCode;
 @Column(name="location_name", nullable=false, length=200) private String locationName;
 @Column(name="location_type", length=100) private String locationType;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="parent_location_id") private Location parentLocation;
 @Column(nullable=false) @Builder.Default private boolean active=true;
 @CreationTimestamp @Column(name="created_at", updatable=false) private LocalDateTime createdAt;
 @UpdateTimestamp @Column(name="updated_at") private LocalDateTime updatedAt;
}
