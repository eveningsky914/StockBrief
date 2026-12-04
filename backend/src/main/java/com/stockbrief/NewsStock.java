package com.stockbrief;

import jakarta.persistence.*;
import java.io.Serializable;

@Entity
@Table(name = "news_stock")
class NewsStock {
    @EmbeddedId
    Key id;

    @MapsId("articleId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "article_id", nullable = false)
    NewsArticle article;

    @MapsId("stockId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stock_id", nullable = false)
    Stock stock;

    @Embeddable
    record Key(Long articleId, Long stockId) implements Serializable {}
}
