package com.example.naim.study.model;

import com.example.naim.model.BaseEntity;
import com.example.naim.model.User;
import com.example.naim.workspace.model.StudyWorkspace;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "concept_mastery", uniqueConstraints = {
    @UniqueConstraint(name = "uk_user_ws_concept", columnNames = {"user_id", "workspace_id", "concept_label"})
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @SuperBuilder
public class ConceptMastery extends BaseEntity {

    public enum MasteryStatus {
        WEAK, LEARNING, MASTERED
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workspace_id", nullable = false)
    private StudyWorkspace workspace;

    @Column(name = "concept_label", nullable = false, length = 200)
    private String conceptLabel;

    @Column(name = "mastery_score", nullable = false)
    @Builder.Default
    private double masteryScore = 0.0;

    @Column(nullable = false)
    @Builder.Default
    private int attempts = 0;

    @Column(name = "correct_count", nullable = false)
    @Builder.Default
    private int correctCount = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private MasteryStatus status = MasteryStatus.WEAK;
}
