package com.listajuegos.repository;

import com.listajuegos.entity.Ranking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RankingRepository extends JpaRepository<Ranking, Long> {

    @Query("SELECT r FROM Ranking r JOIN FETCH r.libraryEntry e JOIN FETCH e.catalogGame " +
           "WHERE r.user.id = :userId AND r.listName = :listName ORDER BY r.position ASC, r.id ASC")
    List<Ranking> findList(@Param("userId") Long userId, @Param("listName") String listName);

    @Query("SELECT r FROM Ranking r JOIN FETCH r.libraryEntry e JOIN FETCH e.catalogGame " +
           "WHERE r.user.id = :userId ORDER BY r.listName ASC, r.position ASC")
    List<Ranking> findAllForUser(@Param("userId") Long userId);

    @Query("SELECT DISTINCT r.listName FROM Ranking r WHERE r.user.id = :userId ORDER BY r.listName")
    List<String> findListNames(@Param("userId") Long userId);

    Optional<Ranking> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndListNameAndLibraryEntryId(Long userId, String listName, Long libraryEntryId);
}
