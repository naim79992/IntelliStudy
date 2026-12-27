package com.example.naim.workspace.model;

import com.example.naim.model.BaseEntity;
import com.example.naim.model.User;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "study_workspaces")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @SuperBuilder
public class StudyWorkspace extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 500)
    private String description;
}
