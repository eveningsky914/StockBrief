package com.stockbrief;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "news_article")
class NewsArticle {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(nullable = false, unique = true, columnDefinition = "CHAR(64)")
    String urlHash;
    @Column(nullable = false)
    String originalUrl;
    @Column(nullable = false)
    String title;
    String summary;
    @Column(nullable = false)
    LocalDateTime publishedAt;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_id", nullable = false)
    NewsSource source;
    @Column(nullable = false)
    boolean isMock;
    @Column(nullable = false)
    long viewCount;
}
