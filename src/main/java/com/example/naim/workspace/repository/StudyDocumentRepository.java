package com.example.naim.workspace.repository;

import com.example.naim.workspace.model.StudyDocument;
import com.example.naim.workspace.model.StudyWorkspace;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StudyDocumentRepository extends JpaRepository<StudyDocument, Long> {
    List<StudyDocument> findByWorkspaceOrderByCreatedAtDesc(StudyWorkspace workspace);
    Optional<StudyDocument> findByWorkspaceAndContentHash(StudyWorkspace workspace, String contentHash);
    Optional<StudyDocument> findByIdAndWorkspaceUserId(Long id, Long userId);
}
