package com.example.naim.workspace.model;

import com.example.naim.model.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "study_documents", uniqueConstraints = {
    @UniqueConstraint(name = "uk_workspace_doc_hash", columnNames = {"workspace_id", "content_hash"})
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @SuperBuilder
public class StudyDocument extends BaseEntity {

    public enum IndexingStatus {
        PENDING, PROCESSING, COMPLETED, FAILED
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workspace_id", nullable = false)
    private StudyWorkspace workspace;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Column(name = "page_count", nullable = false)
    private int pageCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "indexing_status", nullable = false, length = 30)
    @Builder.Default
    private IndexingStatus indexingStatus = IndexingStatus.PENDING;

    @Column(name = "error_message", length = 500)
    private String errorMessage;
}
