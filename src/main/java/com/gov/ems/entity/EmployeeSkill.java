package com.gov.ems.entity;
import jakarta.persistence.*; import lombok.*;
@Entity @Table(name="employee_skills", uniqueConstraints=@UniqueConstraint(name="uk_employee_skill", columnNames={"employee_id","skill_id"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmployeeSkill {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="employee_id", nullable=false) private EmployeeProfile employee;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="skill_id", nullable=false) private Skill skill;
 @Column(name="skill_level", length=50) private String skillLevel;
 @Column(name="other_skill", length=200) private String otherSkill;
 @Column(name="years_of_experience", precision=5, scale=2) private java.math.BigDecimal yearsOfExperience;
}
