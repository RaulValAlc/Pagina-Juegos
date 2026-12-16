package com.listajuegos.service.pricing;

import java.util.Locale;
import java.util.Set;

/**
 * Las tiendas integradas venden juegos digitales para PC. Los precios solo se comparan si la
 * plataforma elegida es compatible, para no mezclar ediciones de consola con claves de PC.
 */
public final class PlatformSupport {

    private static final Set<String> PC_PLATFORMS = Set.of("pc", "windows", "macos", "mac", "linux", "steam deck");

    private PlatformSupport() {
    }

    public static boolean isPriceComparable(String platform) {
        return platform == null || platform.isBlank() || PC_PLATFORMS.contains(platform.trim().toLowerCase(Locale.ROOT));
    }
}
