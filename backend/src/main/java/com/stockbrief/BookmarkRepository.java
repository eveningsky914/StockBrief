package com.stockbrief;

import org.springframework.data.jpa.repository.JpaRepository;

interface BookmarkRepository extends JpaRepository<Bookmark, Long> {
    boolean existsByUserIdAndArticleId(long userId, long articleId);

    void deleteByUserIdAndArticleId(long userId, long articleId);
}
