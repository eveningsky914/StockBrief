package com.stockbrief;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface WatchlistRepository extends JpaRepository<Watchlist, Long> {
    @Query("""
            select s from Watchlist w join w.stock s join fetch s.industry
            where w.user.id = :userId order by s.symbol
            """)
    List<Stock> listStocks(long userId);

    boolean existsByUserIdAndStockId(long userId, long stockId);

    void deleteByUserIdAndStockId(long userId, long stockId);
}
