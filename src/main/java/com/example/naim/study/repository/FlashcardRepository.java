package com.example.naim.study.repository;

import com.example.naim.model.User;
import com.example.naim.study.model.Flashcard;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface FlashcardRepository extends JpaRepository<Flashcard, Long> {
    List<Flashcard> findByUserAndNextReviewAtLessThanEqualOrderByNextReviewAtAsc(User user, LocalDateTime now);
    Optional<Flashcard> findByIdAndUser(Long id, User user);
}
