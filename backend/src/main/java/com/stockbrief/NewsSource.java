package com.stockbrief;

import jakarta.persistence.*;

@Entity
@Table(name = "news_source")
class NewsSource {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(nullable = false, unique = true)
    String code;
    @Column(nullable = false)
    String name;
    String homepageUrl;
}
