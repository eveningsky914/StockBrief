# StockBrief 개발 인계

StockBrief는 관심 종목 뉴스를 조회하는 로컬 웹 앱이자 Code-itda MyCode의 코드 검색 평가용 저장소다. 변경할 때는 관심 종목, 뉴스 수집, 검색, 통계가 실제 API를 통해 동작하도록 유지한다. JPA가 생성하는 쿼리와 JDBC로 명시한 SQL을 모두 포함해 여러 파일을 연결해서 찾아야 하는 평가 사례를 제공한다.

## 로컬에서 처음 확인할 것

JDK 21과 Node.js 22.13 이상인 22 LTS 또는 Node.js 24 이상을 사용한다. 저장소 루트에서 PowerShell 터미널 두 개를 열고 실행한다.

| 구성 | 실행 명령 | 접속 주소 |
| --- | --- | --- |
| 백엔드 | `cd backend` 후 `.\gradlew.bat bootRun` | [API 8090](http://127.0.0.1:8090/api/news) |
| 프론트엔드 | `cd frontend` 후 `npm.cmd ci`, `npm.cmd run dev` | [웹 UI 5190](http://127.0.0.1:5190/) |

기본 H2 프로필에는 단일 사용자 `demo`, 초기 종목 9개, 최근 28일간의 가상 뉴스가 자동으로 준비된다. 앱을 종료하면 H2 데이터가 초기화된다. Mock 뉴스의 `example.com` 링크는 테스트 주소다. Vite의 `/api` 프록시가 8090으로 요청을 전달하므로 화면에서 API 오류가 나면 백엔드가 먼저 응답하는지 확인한다. 서버는 기본적으로 루프백에 바인딩되며, 현재 인증 모델은 로컬 단일 사용자용이다.

## 담당 코드 찾기

| 변경 대상 | 진입점과 확인할 파일 |
| --- | --- |
| 화면과 API 연결 | 화면 상태와 변경 요청은 [App.tsx](../frontend/src/App.tsx), 요청 및 응답 타입은 [api.ts](../frontend/src/api.ts), 포트와 프록시는 [vite.config.ts](../frontend/vite.config.ts) |
| REST 계약 | 경로, 입력 검증, 통계 기본 기간은 [StockBriefController.java](../backend/src/main/java/com/stockbrief/StockBriefController.java) |
| 관심 종목과 즐겨찾기 | [PortfolioService.java](../backend/src/main/java/com/stockbrief/PortfolioService.java)와 JPA 리포지토리. 사용자와 항목의 조합에 유일성 제약이 적용됨 |
| 뉴스 수집과 저장 | [NewsProvider.java](../backend/src/main/java/com/stockbrief/NewsProvider.java) → [MockNewsProvider.java](../backend/src/main/java/com/stockbrief/MockNewsProvider.java) → [NewsCollector.java](../backend/src/main/java/com/stockbrief/NewsCollector.java) → [NewsIngestion.java](../backend/src/main/java/com/stockbrief/NewsIngestion.java) |
| 뉴스 검색과 조회 수 | [NewsQueries.java](../backend/src/main/java/com/stockbrief/NewsQueries.java). 제목·요약 키워드, 심볼 언급, 연결 종목, 출처, 날짜, 정렬이 여기서 결합됨 |
| 통계 | [StatisticsQueries.java](../backend/src/main/java/com/stockbrief/StatisticsQueries.java)와 [StatsPanel.tsx](../frontend/src/StatsPanel.tsx). SQL 열 별칭을 변경하면 프론트엔드 열 매핑도 확인 |
| 스키마와 기본 데이터 | [schema.sql](../database/schema.sql)과 [seed.sql](../database/seed.sql)을 H2와 MySQL이 공유. DDL 변경 시 JPA 매핑과 두 DB의 초기화 경로를 함께 확인 |

## 변경 시 유지할 동작

- **수집과 롤백.** 공급자 호출은 저장 트랜잭션 밖에서 이루어진다. 저장은 `demo` 행에 비관적 잠금을 걸고, 정규화한 기사 URL의 SHA-256 해시와 `UNIQUE` 제약으로 중복을 막는다. 기사·출처·종목 연결·성공 로그는 한 번에 커밋된다. 시드에 없는 심볼이나 저장 오류가 발생하면 배치 전체가 롤백되고, 수집기가 실패 로그를 따로 남긴다. 새 공급자를 연결할 때는 등록된 종목과의 매핑, URL 안정성, 사용할 Spring 빈을 먼저 정한다.
- **시간과 목록.** 발행 시간 및 날짜 필터는 UTC를 기준으로 한다. 종료일은 다음 날 자정 미만으로 변환해 선택한 날 전체를 포함한다. 뉴스 목록은 페이지당 20건과 `hasMore`를 반환한다. 같은 발행 시간 또는 조회 수인 기사의 순서가 바뀌지 않도록 기사 ID까지 정렬 기준에 둔다.
- **통계의 집계 단위.** 일별 집계에는 0건인 날도 포함된다. 산업군은 현재 한 단계의 부모까지 묶으며, 기사 하나가 같은 그룹 내 여러 종목에 연결되어도 한 번만 센다. 인기 순위는 3위 이내의 공동 순위까지 포함한다. 기간 비교는 선택 구간과 바로 앞의 동일한 일수 구간을 사용한다.
- **MyCode 평가 범위.** `backend/src/main/java`와 `database`를 분석하고, 개념별 답과 근거가 있는 `docs/`는 검색 입력에서 제외한다. 개념을 보여주는 쿼리가 어떤 API에서 호출되는지 확인하려면 [DB 개념 매핑](DB_CONCEPT_MAP.md)을 참조한다.

## MySQL과 검증

MySQL 8 사용 시 새 전용 `stockbrief` 스키마를 대상으로 저장소 루트에서 관리 계정으로 `source database/mysql/bootstrap.sql`을 한 번 실행한다. 실행용 계정 스크립트는 [grants.sql](../database/mysql/grants.sql)에 있다. `SPRING_PROFILES_ACTIVE=mysql`, `STOCKBRIEF_DB_USER`, `STOCKBRIEF_DB_PASSWORD`를 실행 셸에 설정하고 백엔드를 시작한다. 기본 DB 주소는 `127.0.0.1:3306/stockbrief`이며, 필요하면 `SPRING_DATASOURCE_URL`로 바꾼다. MySQL 프로필은 시작 시 기존 스키마를 검증한다. 자격 증명은 저장소에 기록하지 않는다. [MySQL 프로필 설정](../backend/src/main/resources/application-mysql.yml)

- **백엔드** · `backend/`에서 `.\gradlew.bat build`. [통합 테스트](../backend/src/test/java/com/stockbrief/StockBriefIntegrationTest.java) 7개가 H2에서 검색, 통계, 동시 수집, 제약조건, 롤백을 검증한다. 테스트는 고정 시계를 사용하므로 `84`건을 기대한다. 실제 앱의 당일 생성 건수는 UTC 시간에 따라 달라진다.
- **프론트엔드** · `frontend/`에서 `npm.cmd ci`, `npm.cmd run build`, `npm.cmd run lint`.
- **HTTP 확인** · `GET /api/news?ticker=NVDA`, `GET /api/stats`, `POST /api/news/refresh` 순으로 확인한다. 새로운 UTC 발행 슬롯에 걸치지 않고 연속으로 수집하면 두 번째 호출의 `inserted`가 0이어야 한다. 기본 관심 종목인 `BNTX`는 무보도 통계를 확인할 때 쓸 수 있다.

### 남은 인계 항목

| 항목 | 확인된 범위와 남은 작업 |
| --- | --- |
| 실제 뉴스 공급자 | Mock 구현으로 서비스 전체가 동작한다. 실제 공급자는 미연동 상태다. |
| MySQL 최소 권한 | 격리된 MySQL 8.0.44에서 관리자 계정으로 스키마와 API를 확인했다. DCL 실행과 제한 계정으로의 부팅·수집 검증이 남았다. |
| 브라우저 검증 | Vite 프록시를 통한 HTTP 요청까지 확인했다. 브라우저에서 관심 종목 등록·삭제, 즐겨찾기, 새로고침, 통계 화면을 직접 조작하는 검증이 남았다. |

초기 구현과 검증 기록은 [WORK_LOG.md](WORK_LOG.md)를 참조한다.
