package com.stockbrief;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface StockRepository extends JpaRepository<Stock, Long> {
    @Query("""
            select s from Stock s join fetch s.industry
            where lower(s.symbol) like :pattern escape '!'
               or lower(s.name) like :pattern escape '!'
            order by s.symbol
            """)
    List<Stock> search(String pattern);
}
