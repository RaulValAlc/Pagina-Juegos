package com.listajuegos.repository;

import com.listajuegos.entity.PriceOffer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface PriceOfferRepository extends JpaRepository<PriceOffer, Long> {

    @Query("SELECT o FROM PriceOffer o WHERE o.catalogGame.id = :gameId ORDER BY o.price ASC")
    List<PriceOffer> findForGame(@Param("gameId") Long gameId);

    @Query("SELECT o FROM PriceOffer o WHERE o.catalogGame.id IN :gameIds")
    List<PriceOffer> findForGames(@Param("gameIds") Collection<Long> gameIds);

    @Modifying
    @Query("DELETE FROM PriceOffer o WHERE o.catalogGame.id = :gameId AND o.provider = :provider")
    void deleteForProvider(@Param("gameId") Long gameId, @Param("provider") String provider);
}
