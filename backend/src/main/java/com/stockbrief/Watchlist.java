package com.stockbrief;

import jakarta.persistence.*;

@Entity
@Table(name = "watchlist")
class Watchlist {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stock_id", nullable = false)
    Stock stock;

    protected Watchlist() {}

    Watchlist(User user, Stock stock) {
        this.user = user;
        this.stock = stock;
    }
}
