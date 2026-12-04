package com.stockbrief;

import java.time.Instant;
import java.util.List;
import java.util.Set;

interface NewsProvider {
    String name();

    List<Item> fetch(Instant now);

    record Source(String code, String name, String homepageUrl) {}

    record Item(Source source, String url, String title, String summary, Instant publishedAt,
                Set<String> symbols, boolean mock, int initialViews) {}
}
