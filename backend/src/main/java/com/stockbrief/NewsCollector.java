package com.stockbrief;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
class NewsCollector {
    private final NewsProvider provider;
    private final NewsIngestion ingestion;
    private final Clock clock;

    NewsCollector(NewsProvider provider, NewsIngestion ingestion, Clock clock) {
        this.provider = provider;
        this.ingestion = ingestion;
        this.clock = clock;
    }

    record Result(int received, int inserted, int duplicates) {}

    Result refresh() {
        Instant started = clock.instant();
        int received = 0;
        try {
            List<NewsProvider.Item> items = provider.fetch(started);
            received = items.size();
            return ingestion.store(provider.name(), started, items);
        } catch (RuntimeException failure) {
            try {
                ingestion.logFailure(provider.name(), started, received, failure.getClass().getSimpleName());
            } catch (RuntimeException logFailure) {
                failure.addSuppressed(logFailure);
            }
            throw failure;
        }
    }
}
