package com.stockbrief;

import org.springframework.data.jpa.repository.JpaRepository;

interface NewsArticleRepository extends JpaRepository<NewsArticle, Long> {}
