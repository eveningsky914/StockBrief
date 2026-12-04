package com.stockbrief;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
class MockNewsProvider implements NewsProvider {
    private static final List<Source> SOURCES = List.of(
            new Source("DEMO_MARKET", "Market Desk (Mock)", "https://example.com/"),
            new Source("DEMO_TECH", "Tech Ledger (Mock)", null),
            new Source("DEMO_INDUSTRY", "Industry Wire (Mock)", null));
    private static final List<Topic> TOPICS = List.of(
            new Topic("Chip demand outlook", "NVDA and AMD discuss accelerator demand.", Set.of("NVDA", "AMD")),
            new Topic("Foundry capacity update", "TSM and NVDA review packaging capacity.", Set.of("TSM", "NVDA")),
            new Topic("Cloud services briefing", "MSFT and ORCL outline cloud expansion.", Set.of("MSFT", "ORCL")),
            new Topic("Construction equipment outlook", "CAT reviews dealer inventory.", Set.of("CAT")),
            new Topic("Shipping volume update", "UPS reviews changes in parcel demand.", Set.of("UPS")),
            new Topic("Vaccine research briefing", "MRNA reviews its research milestones.", Set.of("MRNA")),
            new Topic("Enterprise software outlook", null, Set.of("MSFT")),
            new Topic("Semiconductor supply briefing", "AMD and TSM discuss new production targets.", Set.of("AMD", "TSM")));

    private record Topic(String title, String summary, Set<String> symbols) {}

    @Override
    public String name() {
        return "mock";
    }

    @Override
    public List<Item> fetch(Instant now) {
        LocalDate today = now.atOffset(ZoneOffset.UTC).toLocalDate();
        List<Item> articles = new ArrayList<>();
        for (int daysAgo = 0; daysAgo < 28; daysAgo++) {
            LocalDate date = today.minusDays(daysAgo);
            for (int slot = 0; slot < 3; slot++) {
                Instant published = date.atStartOfDay().plusHours(slot * 5L).toInstant(ZoneOffset.UTC);
                if (published.isAfter(now)) {
                    continue;
                }
                int sequence = Math.floorMod(date.toEpochDay(), 504) * 3 + slot;
                Topic topic = TOPICS.get(sequence % TOPICS.size());
                Source source = SOURCES.get((sequence + date.getDayOfMonth()) % SOURCES.size());
                String url = "https://example.com/stockbrief/" + date + "/" + slot;
                articles.add(new Item(source, url, topic.title() + " (" + date + ")",
                        topic.summary(), published, topic.symbols(), true, 12 + sequence % 31));
            }
        }
        return articles;
    }
}
