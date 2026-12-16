package com.listajuegos.repository;

import com.listajuegos.entity.WishlistItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface WishlistItemRepository extends JpaRepository<WishlistItem, Long> {

    @Query("SELECT w FROM WishlistItem w JOIN FETCH w.catalogGame WHERE w.user.id = :userId ORDER BY w.createdAt DESC")
    List<WishlistItem> findAllForUser(@Param("userId") Long userId);

    @Query("SELECT w FROM WishlistItem w JOIN FETCH w.catalogGame WHERE w.id = :id AND w.user.id = :userId")
    Optional<WishlistItem> findOwned(@Param("id") Long id, @Param("userId") Long userId);

    @Query("SELECT w FROM WishlistItem w JOIN FETCH w.catalogGame WHERE w.user.id = :userId AND w.catalogGame.id = :catalogGameId")
    Optional<WishlistItem> findByUserAndCatalogGame(@Param("userId") Long userId, @Param("catalogGameId") Long catalogGameId);

    @Query("SELECT w FROM WishlistItem w JOIN FETCH w.user WHERE w.catalogGame.id = :catalogGameId")
    List<WishlistItem> findAllByCatalogGame(@Param("catalogGameId") Long catalogGameId);

    boolean existsByUserIdAndCatalogGameId(Long userId, Long catalogGameId);

    long countByUserId(Long userId);

    @Query("SELECT w.catalogGame.rawgId FROM WishlistItem w WHERE w.user.id = :userId AND w.catalogGame.rawgId IN :rawgIds")
    List<Integer> findOwnedRawgIds(@Param("userId") Long userId, @Param("rawgIds") Collection<Integer> rawgIds);
}
