package com.stockbrief;

import jakarta.persistence.*;

@Entity
@Table(name = "bookmark")
class Bookmark {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "article_id", nullable = false)
    NewsArticle article;

    protected Bookmark() {}

    Bookmark(User user, NewsArticle article) {
        this.user = user;
        this.article = article;
    }
}
