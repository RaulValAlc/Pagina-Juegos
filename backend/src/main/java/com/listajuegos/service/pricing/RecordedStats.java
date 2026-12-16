package com.listajuegos.service.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Date;

/**
 * Estadísticas del historial registrado por la aplicación (fuente APP) para un juego.
 *
 * @param minAt   primera vez que se registró el precio mínimo
 * @param prevMin mínimo registrado antes de {@code minAt} (null si el mínimo se registró en la primera consulta)
 */
public record RecordedStats(Long gameId, BigDecimal min, BigDecimal max, BigDecimal avg,
                            LocalDateTime firstAt, LocalDateTime lastAt, LocalDateTime minAt, BigDecimal prevMin) {

    /** Combina las filas de las tres consultas agregadas de PricePointRepository. */
    public static RecordedStats combine(Object[] aggregate, Object minAt, Object prevMin) {
        BigDecimal avg = decimal(aggregate[3]);
        return new RecordedStats(
                ((Number) aggregate[0]).longValue(),
                decimal(aggregate[1]), decimal(aggregate[2]),
                avg == null ? null : avg.setScale(2, RoundingMode.HALF_UP),
                time(aggregate[4]), time(aggregate[5]), time(minAt), decimal(prevMin));
    }

    static BigDecimal decimal(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal bd) {
            return bd;
        }
        return new BigDecimal(value.toString());
    }

    static LocalDateTime time(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime ldt) {
            return ldt;
        }
        if (value instanceof Timestamp ts) {
            return ts.toLocalDateTime();
        }
        if (value instanceof OffsetDateTime odt) {
            return odt.toLocalDateTime();
        }
        if (value instanceof Date d) {
            return new Timestamp(d.getTime()).toLocalDateTime();
        }
        return LocalDateTime.parse(value.toString().replace(' ', 'T'));
    }
}
