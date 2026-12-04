# DB 개념 매핑

경로는 저장소 루트 기준입니다. 표의 `Java/`는 `backend/src/main/java/com/stockbrief/`를 가리킵니다. 행 번호와 메서드명은 코드 위치를 찾는 데 사용할 수 있습니다.

- **직접**은 스키마나 SQL에 표현된 사례, **간접**은 ORM이나 트랜잭션 매니저가 SQL을 생성하거나 JDBC 연결 상태를 관리하는 사례입니다.
- 이 문서는 평가 참고 자료입니다. MyCode 분석 입력에서 `docs/`를 제외합니다.

| 번호 | 개념명 | 적용 여부 및 방식 | 기능과 코드 위치 |
| --- | --- | --- | --- |
| 1 | 데이터 모델의 이해 | 적용 · 직접/간접 | 사용자, 관심 종목, 기사와 관심 기록의 수명과 관계를 모델링. `database/schema.sql:1`–`85`, `Java/StockBriefController.java`의 자원 경로 |
| 2 | 엔터티 | 적용 · 직접/간접 | 9개 테이블 및 ORM 매핑. `database/schema.sql:1`, `Java/Stock.java:5`, `Java/NewsArticle.java:6`, `Java/NewsSource.java:5` |
| 3 | 속성 | 적용 · 직접/간접 | 기사 제목, 발행 시간, 가상 여부, 조회 수의 형과 제약. `database/schema.sql:38`, `Java/NewsArticle.java:13` |
| 4 | 관계 | 적용 · 직접/간접 | 출처와 기사 1:N, 기사와 종목 N:M, 산업군 자기 참조. `database/schema.sql:6,38,52`, `Java/NewsStock.java:9`, `Java/Industry.java:17` |
| 5 | 식별자 | 적용 · 직접/간접 | 기사 ID, 기사-종목 복합 PK, 사용자별 관심 종목·즐겨찾기 유일성. `database/schema.sql:22,38,52,60`, `Java/NewsStock.java:23` |
| 6 | 정규화 | 적용 · 직접 | 출처·산업군을 종목·기사에서 분리. 다중 종목과 사용자 목록 관계를 연결 테이블에 저장. `database/schema.sql:6,14,22,31,38,52,60` |
| 7 | 관계와 조인의 이해 | 적용 · 직접/간접 | 한 기사의 여러 종목을 묶어 목록의 한 행으로 반환. 관심 종목 조회는 관계를 따라 JPQL fetch join. `Java/NewsQueries.java:40`, `Java/WatchlistRepository.java:8` |
| 8 | 모델이 표현하는 트랜잭션의 이해 | 적용 · 직접/간접 | 한 번의 수집에 출처·기사·종목 연결·성공 기록을 저장. 실패 기록은 롤백 이후 저장. `Java/NewsCollector.java:22`, `Java/NewsIngestion.java:35` |
| 9 | Null 속성의 이해 | 적용 · 직접/간접 | 요약과 언론사 홈페이지의 부재, 부모가 없는 산업군, 무보도 언론사의 평균 조회 수. `database/schema.sql:6,31,38`, `Java/NewsQueries.java:69`, `Java/StatisticsQueries.java:120` |
| 10 | 본질식별자 vs 인조식별자 | 적용 · 직접/간접 | 종목의 심볼과 사용자명은 유일한 도메인 키이며, FK는 생성된 ID를 사용. `database/schema.sql:1,14,22`, `Java/Stock.java:8` |
| 11 | 관계형 데이터베이스 개요 | 적용 · 직접/간접 | 행과 열, PK·FK 및 제약조건으로 조회·변경의 무결성을 유지. `database/schema.sql:1`, `backend/src/main/resources/application.yml:5` |
| 12 | SELECT 문 | 적용 · 직접/간접 | 언론사 목록과 수집 중 단건 조회, 리포지토리의 존재 여부 조회. `Java/NewsQueries.java:115`, `Java/NewsIngestion.java:49`, `Java/BookmarkRepository.java:6` |
| 13 | 함수 | 적용 · 직접/간접 | `LOWER`, `UPPER`, `COALESCE`, `CAST`로 검색과 일별 그룹을 구성. `Java/NewsQueries.java:56,69`, `Java/StatisticsQueries.java:53,65` |
| 14 | WHERE 절 | 적용 · 직접/간접 | 기간과 출처, 텍스트 및 관계 조건으로 목록을 제한. `Java/NewsQueries.java:52`, `Java/StockRepository.java:10` |
| 15 | GROUP BY - HAVING 절 | 적용 · 직접 | 언론사별로 묶은 뒤 최소 기사 수 조건 적용. `Java/StatisticsQueries.java:119` |
| 16 | ORDER BY 절 | 적용 · 직접/간접 | 최신순·인기순과 ID 보조 정렬, 종목 심볼순 정렬. `Java/NewsQueries.java:101`, `Java/StockRepository.java:13` |
| 17 | 조인 | 적용 · 직접/간접 | 기사·출처·사용자 즐겨찾기 및 종목 연결 조회. `Java/NewsQueries.java:40`, `Java/WatchlistRepository.java:8` |
| 18 | 표준 조인 | 적용 · 직접 | `INNER JOIN`으로 랭킹 대상을 지정하고 `LEFT JOIN`으로 기사 0건인 종목도 포함. 시드에서 `CROSS JOIN` 사용. `Java/StatisticsQueries.java:44,80`, `database/seed.sql:37` |
| 19 | 서브쿼리 | 적용 · 직접 | `EXISTS`로 관심 종목 기사 필터, `NOT EXISTS`로 무보도 관심 종목 조회. `Java/NewsQueries.java:75,84`, `Java/StatisticsQueries.java:112` |
| 20 | 집합 연산자 | 적용 · 직접 | 선택 기간과 직전 동일 길이 기간의 집계를 `UNION ALL`로 결합. `Java/StatisticsQueries.java:129` |
| 21 | 그룹 함수 | 적용 · 직접 | `COUNT`, `COUNT(DISTINCT ...)`, `SUM`, `AVG` 및 종목 심볼의 `GROUP_CONCAT`. `Java/StatisticsQueries.java:44,53,120`, `Java/NewsQueries.java:44` |
| 22 | 윈도우 함수 | 적용 · 직접 | `RANK`로 조회 수 공동 순위, `ROW_NUMBER`로 관심 종목당 최신 기사 1건. `Java/StatisticsQueries.java:75,90` |
| 23 | Top N 쿼리 | 적용 · 직접 | `ORDER BY`와 `LIMIT`으로 인기·최신 목록 페이지를 만들고 순위 3위 이내의 기사도 조회. `Java/NewsQueries.java:101`, `Java/StatisticsQueries.java:85` |
| 24 | 계층형 질의와 셀프 조인 | 적용 · 직접 | 산업군의 부모를 셀프 조인해 상위 산업군으로 집계. 시드 모델은 최대 2단계. `Java/StatisticsQueries.java:52`, `database/schema.sql:6` |
| 25 | PIVOT / UNPIVOT 절 | 미적용 | 대상 MySQL 8에 해당 절이 없고 통계 API는 행 단위 결과를 사용 |
| 26 | 정규 표현식 | 적용 · 직접 | `REGEXP_LIKE`와 토큰 경계로 본문의 종목 심볼 언급 검색. `Java/NewsQueries.java:62` |
| 27 | DML | 적용 · 직접/간접 | JDBC 수집 `INSERT`, 조회 수 `UPDATE`, JPA 관심 종목/북마크 추가·삭제. `Java/NewsIngestion.java:53,66,98`, `Java/NewsQueries.java:122`, `Java/PortfolioService.java:44` |
| 28 | TCL | 적용 · 간접 | Spring이 수집 성공 시 커밋, 오류 시 롤백을 실행. 비관적 잠금과 트랜잭션 격리도 런타임 적용. `Java/NewsIngestion.java:35`, `Java/UserRepository.java:13`, `Java/StatisticsQueries.java:31` |
| 29 | DDL | 적용 · 직접 | `CREATE TABLE`, 유일성 추가 `ALTER TABLE`, 인덱스. `database/schema.sql:1,68,83` |
| 30 | DCL | 작성 · 직접 | MySQL 런타임 계정에 필요한 스키마와 테이블 권한을 `GRANT`로 명시. 애플리케이션 실행 시 적용되지 않음. `database/mysql/grants.sql:2` |

MyCode에서 짧은 SQL은 `NewsQueries.sources`와 `recordView`로, 여러 줄 SQL은 `StatisticsQueries.report`와 `NewsQueries.search`로 확인할 수 있습니다. 수집의 전체 동작은 `NewsProvider`, `MockNewsProvider`, `NewsCollector`, `NewsIngestion`, `UserRepository` 그리고 `database/schema.sql`의 문맥을 함께 사용합니다.
