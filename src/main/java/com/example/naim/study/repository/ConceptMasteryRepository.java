package com.example.naim.study.repository;

import com.example.naim.model.User;
import com.example.naim.study.model.ConceptMastery;
import com.example.naim.workspace.model.StudyWorkspace;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ConceptMasteryRepository extends JpaRepository<ConceptMastery, Long> {
    Optional<ConceptMastery> findByUserAndWorkspaceAndConceptLabelIgnoreCase(
        User user, StudyWorkspace workspace, String conceptLabel);

    List<ConceptMastery> findByUserAndWorkspace(User user, StudyWorkspace workspace);
}
