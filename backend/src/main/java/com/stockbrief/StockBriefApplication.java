package com.stockbrief;

import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class StockBriefApplication {
    public static void main(String[] args) {
        SpringApplication.run(StockBriefApplication.class, args);
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    ApplicationRunner seedNews(NewsCollector collector, @Value("${stockbrief.seed-news}") boolean seed) {
        return args -> {
            if (seed) {
                collector.refresh();
            }
        };
    }
}
