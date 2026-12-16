package com.listajuegos.dto;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** Las fechas se guardan en UTC; en la API se exponen con zona (ISO-8601 con "Z"). */
public final class Times {
    private Times() {
    }

    public static OffsetDateTime utc(LocalDateTime value) {
        return value == null ? null : value.atOffset(ZoneOffset.UTC);
    }

    public static LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }
}
