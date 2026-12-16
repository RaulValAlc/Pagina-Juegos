package com.listajuegos.service;

import com.listajuegos.dto.NotificationResponse;
import com.listajuegos.dto.Times;
import com.listajuegos.entity.CatalogGame;
import com.listajuegos.entity.Notification;
import com.listajuegos.entity.WishlistItem;
import com.listajuegos.enums.NotificationType;
import com.listajuegos.exception.ResourceNotFoundException;
import com.listajuegos.repository.NotificationRepository;
import com.listajuegos.repository.WishlistItemRepository;
import com.listajuegos.service.pricing.PlatformSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final WishlistItemRepository wishlistRepository;

    @Transactional(readOnly = true)
    public Page<NotificationResponse> list(Long userId, int page, int size) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId,
                        PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 50)))
                .map(Mappers::toNotification);
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadAtIsNull(userId);
    }

    @Transactional
    public void markRead(Long id, Long userId) {
        Notification n = notificationRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notificación no encontrada"));
        if (n.getReadAt() == null) {
            n.setReadAt(Times.nowUtc());
        }
    }

    @Transactional
    public int markAllRead(Long userId) {
        return notificationRepository.markAllRead(userId, Times.nowUtc());
    }

    /**
     * Se ejecuta dentro de la transacción que guarda los precios nuevos. Genera alertas de
     * precio objetivo (una vez por cruce del umbral) y de nuevo mínimo registrado.
     */
    @Transactional
    public void onPricesUpdated(CatalogGame game, BigDecimal bestPrice, String bestStore, BigDecimal previousRecordedLow) {
        if (bestPrice == null) {
            return;
        }
        boolean newLow = previousRecordedLow != null && bestPrice.compareTo(previousRecordedLow) < 0;
        for (WishlistItem item : wishlistRepository.findAllByCatalogGame(game.getId())) {
            if (!PlatformSupport.isPriceComparable(item.getPlatform())) {
                continue;
            }
            BigDecimal target = item.getTargetPrice();
            if (target != null) {
                if (bestPrice.compareTo(target) <= 0) {
                    if (item.getTargetNotifiedAt() == null) {
                        create(item, NotificationType.TARGET_PRICE_REACHED,
                                game.getName() + " ha alcanzado tu precio objetivo",
                                "Disponible por " + format(bestPrice) + " en " + bestStore
                                        + " (objetivo: " + format(target) + ").", game.getId());
                        item.setTargetNotifiedAt(Times.nowUtc());
                    }
                } else if (item.getTargetNotifiedAt() != null) {
                    // El precio volvió a subir: se volverá a avisar en el próximo cruce.
                    item.setTargetNotifiedAt(null);
                }
            }
            if (newLow) {
                create(item, NotificationType.NEW_LOW,
                        "Nuevo mínimo registrado: " + game.getName(),
                        format(bestPrice) + " en " + bestStore + " (mínimo anterior registrado: "
                                + format(previousRecordedLow) + ").", game.getId());
            }
        }
    }

    private void create(WishlistItem item, NotificationType type, String title, String message, Long gameId) {
        notificationRepository.save(Notification.builder()
                .user(item.getUser())
                .type(type)
                .title(title.length() > 200 ? title.substring(0, 200) : title)
                .message(message)
                .catalogGameId(gameId)
                .build());
    }

    private static String format(BigDecimal amount) {
        NumberFormat nf = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-ES"));
        return nf.format(amount);
    }
}
