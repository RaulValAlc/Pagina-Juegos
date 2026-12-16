package com.listajuegos.repository;

import com.listajuegos.entity.CatalogGame;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CatalogGameRepository extends JpaRepository<CatalogGame, Long> {

    Optional<CatalogGame> findByRawgId(Integer rawgId);

    /** Juegos de alguna wishlist cuyos precios están caducados (o nunca se consultaron). */
    @Query("SELECT DISTINCT c FROM WishlistItem w JOIN w.catalogGame c " +
           "WHERE c.pricesUpdatedAt IS NULL OR c.pricesUpdatedAt < :staleBefore " +
           "ORDER BY c.pricesUpdatedAt ASC NULLS FIRST")
    List<CatalogGame> findWishlistedWithStalePrices(@Param("staleBefore") LocalDateTime staleBefore, Pageable pageable);
}
