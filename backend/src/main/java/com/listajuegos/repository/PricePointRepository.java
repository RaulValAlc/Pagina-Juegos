package com.listajuegos.repository;

import com.listajuegos.entity.PricePoint;
import com.listajuegos.enums.PriceSource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PricePointRepository extends JpaRepository<PricePoint, Long> {

    Optional<PricePoint> findFirstByCatalogGameIdAndStoreKeyAndSourceOrderByRecordedAtDesc(
            Long catalogGameId, String storeKey, PriceSource source);

    @Query("SELECT p FROM PricePoint p WHERE p.catalogGame.id = :gameId AND p.currency = :currency " +
           "AND p.recordedAt >= :since ORDER BY p.recordedAt ASC")
    List<PricePoint> findHistory(@Param("gameId") Long gameId,
                                 @Param("currency") String currency,
                                 @Param("since") LocalDateTime since);

    boolean existsByCatalogGameIdAndStoreKeyAndSourceAndRecordedAt(Long catalogGameId, String storeKey,
                                                                    PriceSource source, LocalDateTime recordedAt);

    /*
     * Estadísticas del historial registrado por la aplicación para varios juegos a la vez
     * (tres consultas agregadas en total, sin N+1). JPQL portable entre PostgreSQL y H2.
     */

    /** [gameId, min, max, avg, primera fecha, última fecha] */
    @Query("SELECT p.catalogGame.id, MIN(p.price), MAX(p.price), CAST(AVG(p.price) AS BigDecimal), " +
           "MIN(p.recordedAt), MAX(p.recordedAt) FROM PricePoint p " +
           "WHERE p.source = :source AND p.currency = :currency AND p.catalogGame.id IN :gameIds " +
           "GROUP BY p.catalogGame.id")
    List<Object[]> aggregates(@Param("gameIds") Collection<Long> gameIds, @Param("currency") String currency,
                              @Param("source") PriceSource source);

    /** [gameId, primera vez que se registró el precio mínimo] */
    @Query("SELECT p.catalogGame.id, MIN(p.recordedAt) FROM PricePoint p " +
           "WHERE p.source = :source AND p.currency = :currency AND p.catalogGame.id IN :gameIds " +
           "AND p.price = (SELECT MIN(r.price) FROM PricePoint r WHERE r.catalogGame = p.catalogGame " +
           "               AND r.source = :source AND r.currency = :currency) " +
           "GROUP BY p.catalogGame.id")
    List<Object[]> firstTimeAtLow(@Param("gameIds") Collection<Long> gameIds, @Param("currency") String currency,
                                  @Param("source") PriceSource source);

    /** [gameId, mínimo registrado antes de alcanzar el mínimo actual] */
    @Query("SELECT p.catalogGame.id, MIN(p.price) FROM PricePoint p " +
           "WHERE p.source = :source AND p.currency = :currency AND p.catalogGame.id IN :gameIds " +
           "AND p.recordedAt < (SELECT MIN(q.recordedAt) FROM PricePoint q WHERE q.catalogGame = p.catalogGame " +
           "    AND q.source = :source AND q.currency = :currency " +
           "    AND q.price = (SELECT MIN(r.price) FROM PricePoint r WHERE r.catalogGame = p.catalogGame " +
           "                   AND r.source = :source AND r.currency = :currency)) " +
           "GROUP BY p.catalogGame.id")
    List<Object[]> lowBeforeCurrentLow(@Param("gameIds") Collection<Long> gameIds, @Param("currency") String currency,
                                       @Param("source") PriceSource source);
}
