# StockBrief

StockBrief는 관심 종목 뉴스를 모으고 검색하는 개인용 웹 앱입니다. CodeItda MyCode의 DB 개념 검색을 평가할 수 있도록 JPA로 구현한 데이터 변경과 JDBC로 작성한 검색·통계 쿼리를 함께 사용합니다.

기본 실행 환경은 단일 사용자 `demo`와 H2입니다. 종목 9개와 최근 28일간의 가상 뉴스 약 84건이 자동으로 준비됩니다. 같은 날 다시 수집하면 이미 저장한 URL은 건너뜁니다. 가상 기사의 원문 링크는 `example.com`의 테스트 주소입니다.

## 실행

JDK 21과 Node.js 22.13 이상인 22 LTS 또는 24 이상을 권장합니다. Gradle은 저장소에 포함된 Wrapper를 사용합니다. 처음 실행할 때는 Gradle과 npm 의존성을 내려받을 수 있어야 합니다.

PowerShell 터미널 1에서 백엔드를 실행합니다.

```powershell
cd backend
.\gradlew.bat bootRun
```

PowerShell 터미널 2에서 프론트엔드를 실행합니다.

```powershell
cd frontend
npm.cmd ci
npm.cmd run dev
```

웹 UI는 [127.0.0.1:5190](http://127.0.0.1:5190), REST API는 [127.0.0.1:8090/api/news](http://127.0.0.1:8090/api/news)에서 열립니다. Vite는 `/api` 요청을 백엔드에 전달합니다. H2 데이터는 백엔드를 종료하면 초기화됩니다. macOS·Linux에서는 `./gradlew`와 `npm`을 사용합니다.

## 기능

- 종목명·심볼 검색, 관심 종목 추가·삭제 및 관련 뉴스 조회
- 제목·요약 키워드, 본문 심볼 언급, 연결 종목, 출처, 날짜, 관심 종목, 즐겨찾기 필터
- 최신순·조회 수순 정렬, 원문 열기, 즐겨찾기, 수동 뉴스 새로고침
- 종목·산업군·일별 기사 수, 종목별 인기 순위, 관심 종목별 최신 기사와 무보도 종목, 언론사별 보도량, 직전 동일 길이 기간과의 비교

날짜는 UTC 기준이며 조회 기간의 시작일과 종료일을 모두 포함합니다. 통계 기본 범위는 최근 14일이고, 최대 366일까지 조회됩니다. 산업군 통계는 상위 산업군 기준으로 여러 소속 종목에 연결된 기사도 그룹 안에서 한 번만 셉니다. 인기 순위는 조회 수의 공동 순위를 보존합니다.

## MySQL 8로 실행

관리 권한이 있고 이 프로젝트를 위한 새 `stockbrief` 스키마를 초기화할 때 저장소 루트에서 실행합니다. 초기화는 스키마당 한 번 실행합니다.

```powershell
mysql -h 127.0.0.1 -u <admin-user> -p -e "source database/mysql/bootstrap.sql"
mysql -h 127.0.0.1 -u <admin-user> -p -e "source database/mysql/grants.sql"
```

두 번째 스크립트는 `stockbrief_app@127.0.0.1` 계정을 생성하고 무작위 비밀번호를 출력합니다. 같은 이름의 계정이 이미 있다면 로컬 관리자가 기존 계정과 권한을 확인한 뒤 사용할 계정을 지정합니다. 애플리케이션은 MySQL 프로필에서 스키마를 검증하고 DDL과 DCL을 자동 실행하지 않습니다.

MySQL 런타임 자격 증명을 현재 셸의 `STOCKBRIEF_DB_USER` 및 `STOCKBRIEF_DB_PASSWORD` 환경 변수에 설정한 뒤 실행합니다.

```powershell
$env:SPRING_PROFILES_ACTIVE = 'mysql'
cd backend
.\gradlew.bat bootRun
```

기본 대상은 `127.0.0.1:3306/stockbrief`입니다. 포트가 다르면 `SPRING_DATASOURCE_URL`에 해당 StockBrief 스키마의 JDBC URL을 지정할 수 있습니다.

## REST API

| 메서드 | 경로 | 쿼리 또는 동작 |
| --- | --- | --- |
| GET | `/api/stocks` | `q`로 종목명과 심볼 검색 |
| GET | `/api/watchlist` | 관심 종목 목록 |
| PUT, DELETE | `/api/watchlist/{stockId}` | 관심 종목 추가·삭제 |
| GET | `/api/news` | `q`, `ticker`, `stockId`, `sourceId`, `from`, `to`, `watched`, `bookmarked`, `sort`, `page` |
| GET | `/api/sources` | 언론사 목록 |
| POST | `/api/news/refresh` | 수집·신규 저장·중복 집계 |
| POST | `/api/news/{id}/view` | 조회 수 증가 |
| PUT, DELETE | `/api/bookmarks/{id}` | 북마크 추가·삭제 |
| GET | `/api/stats` | `from`, `to`, `minSourceArticles` |

날짜 형식은 `YYYY-MM-DD`입니다. 뉴스 정렬은 `LATEST` 또는 `POPULAR`이며 페이지 인덱스는 0부터 시작합니다.

## 검증

```powershell
cd backend
.\gradlew.bat build
cd ../frontend
npm.cmd ci
npm.cmd run build
npm.cmd run lint
```

MyCode 권장 분석 경로는 `backend/src/main/java`와 `database`입니다. 엔터티에서 API까지 연결한 코드와 운영 SQL을 함께 포함합니다. 개념별 매핑과 평가 기록은 [DB 개념 매핑](docs/DB_CONCEPT_MAP.md)과 [작업 기록](docs/WORK_LOG.md)에 있습니다.
