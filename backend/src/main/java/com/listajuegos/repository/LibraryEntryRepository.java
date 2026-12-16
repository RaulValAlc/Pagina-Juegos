package com.listajuegos.repository;

import com.listajuegos.entity.LibraryEntry;
import com.listajuegos.enums.GameStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LibraryEntryRepository extends JpaRepository<LibraryEntry, Long>, JpaSpecificationExecutor<LibraryEntry> {

    @Query("SELECT e FROM LibraryEntry e JOIN FETCH e.catalogGame LEFT JOIN FETCH e.review " +
           "WHERE e.id = :id AND e.user.id = :userId")
    Optional<LibraryEntry> findOwned(@Param("id") Long id, @Param("userId") Long userId);

    @Query("SELECT e FROM LibraryEntry e JOIN FETCH e.catalogGame LEFT JOIN FETCH e.review " +
           "WHERE e.catalogGame.id = :catalogGameId AND e.user.id = :userId")
    Optional<LibraryEntry> findByUserAndCatalogGame(@Param("userId") Long userId,
                                                    @Param("catalogGameId") Long catalogGameId);

    boolean existsByUserIdAndCatalogGameId(Long userId, Long catalogGameId);

    @Query("SELECT e.status, COUNT(e) FROM LibraryEntry e WHERE e.user.id = :userId GROUP BY e.status")
    List<Object[]> countByStatus(@Param("userId") Long userId);

    @Query("SELECT e FROM LibraryEntry e JOIN FETCH e.catalogGame WHERE e.user.id = :userId ORDER BY e.createdAt DESC")
    List<LibraryEntry> findRecent(@Param("userId") Long userId, Pageable pageable);

    @Query("SELECT e FROM LibraryEntry e JOIN FETCH e.catalogGame " +
           "WHERE e.user.id = :userId AND e.personalRating IS NOT NULL " +
           "ORDER BY e.personalRating DESC, e.updatedAt DESC")
    List<LibraryEntry> findTopRated(@Param("userId") Long userId, Pageable pageable);

    @Query("SELECT DISTINCT e.platform FROM LibraryEntry e WHERE e.user.id = :userId AND e.platform IS NOT NULL")
    List<String> findDistinctPlatforms(@Param("userId") Long userId);

    @Query("SELECT c.genres FROM LibraryEntry e JOIN e.catalogGame c WHERE e.user.id = :userId AND c.genres IS NOT NULL")
    List<String> findGenreStrings(@Param("userId") Long userId);

    @Query("SELECT e.catalogGame.id FROM LibraryEntry e WHERE e.user.id = :userId AND e.catalogGame.rawgId IN :rawgIds")
    List<Long> findCatalogIdsByRawgIds(@Param("userId") Long userId, @Param("rawgIds") Collection<Integer> rawgIds);

    @Query("SELECT e.catalogGame.rawgId FROM LibraryEntry e WHERE e.user.id = :userId AND e.catalogGame.rawgId IN :rawgIds")
    List<Integer> findOwnedRawgIds(@Param("userId") Long userId, @Param("rawgIds") Collection<Integer> rawgIds);

    long countByUserIdAndStatus(Long userId, GameStatus status);
}
