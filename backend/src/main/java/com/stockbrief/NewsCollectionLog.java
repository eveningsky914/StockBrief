package com.stockbrief;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "news_collection_log")
class NewsCollectionLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(nullable = false)
    String provider;
    @Column(nullable = false)
    LocalDateTime startedAt;
    @Column(nullable = false)
    LocalDateTime finishedAt;
    @Column(nullable = false)
    String status;
    @Column(nullable = false)
    int receivedCount;
    @Column(nullable = false)
    int insertedCount;
    @Column(nullable = false)
    int duplicateCount;
    String errorMessage;
}
