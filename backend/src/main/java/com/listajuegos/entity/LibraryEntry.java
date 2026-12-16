package com.listajuegos.entity;

import com.listajuegos.enums.GameStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Juego dentro de la biblioteca personal de un usuario. */
@Entity
@Table(name = "library_entries")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LibraryEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "catalog_game_id", nullable = false)
    private CatalogGame catalogGame;

    @Column(length = 255)
    private String platform;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GameStatus status;

    @Column(name = "personal_rating")
    private Integer personalRating;

    @Column(name = "hours_played")
    private Integer hoursPlayed;

    @Column(name = "started_on")
    private LocalDate startedOn;

    @Column(name = "finished_on")
    private LocalDate finishedOn;

    @OneToOne(mappedBy = "libraryEntry", fetch = FetchType.LAZY, cascade = CascadeType.REMOVE)
    private Review review;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
