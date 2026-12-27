package com.example.naim.workspace.repository;

import com.example.naim.model.User;
import com.example.naim.workspace.model.StudyWorkspace;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StudyWorkspaceRepository extends JpaRepository<StudyWorkspace, Long> {
    List<StudyWorkspace> findByUserOrderByUpdatedAtDesc(User user);
    Optional<StudyWorkspace> findByIdAndUser(Long id, User user);
}
