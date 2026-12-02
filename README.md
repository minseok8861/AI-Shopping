# AI Shopping

Java 21, Spring Boot 4.1.0, PostgreSQL과 React/Vite를 사용하는 프로젝트입니다.

## 로컬 환경 설정

상품 데이터·이미지와 실제 상품 API·화면 연결을 완료했습니다. [로컬 실행 안내](docs/local-run.md)에서 이 PC의 재실행, 새 PC의 최초 설정, 환경변수와 오류 해결 방법을 순서대로 확인할 수 있습니다. [최종 검증 기록](docs/validation.md)에 테스트 결과와 남은 범위를 정리했습니다.

세부 절차는 [DB 준비](docs/local-database.md), [카탈로그 등록](docs/catalog.md), [프론트 안내](docs/frontend.md)를 참고합니다. 기존 단일 상품 테이블은 백업 후 명시적으로 교체해야 합니다. `frontend/README.md`는 기존 React + Vite 원문을 유지합니다.

필요한 도구는 JDK 21, PostgreSQL, Node.js와 npm입니다. 카탈로그 등록 파일 생성에는 Python 3.9 이상이 필요하며 외부 Python 패키지는 사용하지 않습니다. Gradle은 저장소의 Wrapper를 사용합니다.

저장소 루트에서 실행합니다.

```powershell
if (-not (Test-Path -LiteralPath .env)) { Copy-Item .env.example .env }
```

`.env`의 `DB_PASSWORD`를 로컬 PostgreSQL 계정의 실제 비밀번호로 바꾸고, 필요하면 URL과 사용자명도 수정합니다. `.env`는 Git에서 제외됩니다.

| 환경변수 | 용도 | local 프로필 기본값 |
| --- | --- | --- |
| `DB_URL` | PostgreSQL JDBC 접속 주소 | `jdbc:postgresql://localhost:5432/ai_shopping_local` |
| `DB_USERNAME` | PostgreSQL 사용자 | `ai_shopping_local` |
| `DB_PASSWORD` | PostgreSQL 비밀번호 | 없음, 직접 지정 |
| `SERVER_PORT` | 백엔드 HTTP 포트 | `8080` |

`local` 프로필은 루트의 `.env`를 Java properties 형식으로 읽습니다. `KEY=value`로 작성하며 `export`나 값을 감싸는 따옴표를 사용하지 않습니다. 값에 실제 역슬래시가 있으면 `\\`로 적습니다. 운영체제 환경변수는 `.env`보다 우선합니다. 로딩 방식은 [Spring Boot 외부 설정 문서](https://docs.spring.io/spring-boot/reference/features/external-config.html)를 따릅니다.

`local` 이외의 프로필에서는 `.env`를 읽지 않으며 `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`를 실행 환경에 지정해야 합니다. `local` 프로필도 명시적으로 활성화해야 합니다.

## 실행

JDK 21을 사용하도록 `JAVA_HOME`을 지정합니다. 다음 경로는 이 PC의 설치 경로이며 다른 PC에서는 실제 경로로 바꿉니다.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
.\gradlew.bat bootRun --args='--spring.profiles.active=local'
```

DB와 계정은 미리 생성돼 있어야 합니다. `scripts/initialize-local-database.ps1`이 회원·상품·옵션 테이블을 준비합니다. `ddl-auto=validate`는 기존 테이블 구조를 확인하며 테이블을 생성하거나 변경하지 않습니다. 아직 스키마가 준비되지 않은 DB에서는 기동이 실패합니다.

프론트엔드는 별도 터미널에서 실행합니다.

```powershell
Set-Location frontend
npm ci
npm run dev
```

프론트엔드 주소는 `http://localhost:3000`, 기본 백엔드 주소는 `http://localhost:8080`입니다. 상품·회원 API와 백엔드 CORS는 이 주소를 기준으로 하므로 기본 포트를 사용합니다. `http://localhost:3000/products`에서 실제 상품 목록을 볼 수 있습니다. 필요하면 `frontend/.env.local`의 `VITE_API_BASE_URL`로 상품·회원 API 주소를 함께 바꿀 수 있으며, 이미지 URL과 백엔드 CORS도 접속 환경에 맞춰야 합니다.

## 검증

전체 테스트는 테스트 전용 H2 메모리 DB에서 실행하며 PostgreSQL 준비나 `.env`가 필요하지 않습니다. 상품 통합 테스트는 임의 포트의 HTTP 서버에서 API도 검증합니다.

```powershell
.\gradlew.bat test
```

테스트는 H2의 상품 데이터와 HTTP로 제공되는 이미지 53장의 해시를 확인합니다. 실제 PostgreSQL 데이터는 테스트와 별도로 카탈로그 등록 도구로 넣습니다. PostgreSQL 초기화·회원 보존·롤백·백업 복원 검증은 [DB 안내](docs/local-database.md), 카탈로그 재등록·이미지 URL 변경 검증은 [카탈로그 안내](docs/catalog.md)를 참고합니다.

## 상품 API

| 요청 | 응답 / 동작 |
| --- | --- |
| `GET /products` | 상품 레코드 목록. 각 상품에 모든 `variants[]` 포함 |
| `GET /products/{id}` | 상품 상세와 모든 색상·사이즈 variant |
| `POST /products` | 상품과 옵션 등록. 단일 옵션 필드 또는 여러 옵션 `variants[]` 지원 |
| `PUT /products/{id}` | 상품 수정. `variants[]` 입력 시 SKU 기준으로 기존 옵션을 수정하고 새 옵션 추가, 누락 옵션 삭제 |
| `DELETE /products/{id}` | 옵션을 먼저 삭제한 뒤 상품 삭제 |
| `GET /products/search?keyword=코트` | 상품명 검색 |
| `GET /products/category?category=TOP` | 분류별 상품 조회 |
| `GET /products/gender?gender=MEN` | 성별별 상품 조회 |
| `GET /products/color?color=BLACK`, `GET /products/size?size=M` | variant 색상·사이즈별 상품 조회 |
| `GET /products/filter` | 속성 필터와 정렬·페이지 조회 |
| `GET /products/sort?sort=priceAsc` | 정렬 목록 |
| `GET /products/page?page=0&size=10&sort=latest` | 페이지 조회 |

상품 응답 최상위에는 `id`, `productCode`, 상품명·분류·성별·가격·기장·핏 등 공통 필드와 `aiMetadata`가 있습니다. `variants[]`에는 옵션별 `id`, `sku`, `color`, `size`, `sizeUnit`, `stockQuantity`, `imageKey`, `imageUrl`, `visualMetadata`가 들어갑니다. 프론트는 이 배열을 색상별 카드와 SKU·사이즈·재고 선택지로 변환합니다. API 응답은 상품 레코드와 옵션 배열 구조입니다.

`GET /products/filter`는 `gender`, `category`, `subCategory`, `fit`, `pattern`, `length`, `sleeveLength`, `neckline`, `minPrice`, `maxPrice`, `color`, `size`, `inStock`, `keyword`, `page`, `pageSize`, `sort`를 지원합니다. 카테고리는 `TOP`, `BOTTOM`, `OUTER`, `DRESS`, `SHOES`입니다. `MEN`·`WOMEN` 조회에는 `UNISEX` 상품도 포함됩니다. 의류는 `size=M`, 신발은 `size=250`처럼 조회합니다. 페이지는 0부터 시작하고 `pageSize`는 1~100, 정렬 값은 `latest`, `priceAsc`, `priceDesc`입니다. 필터 결과는 상품 레코드 단위로 Page 응답의 `content`에 반환됩니다.

등록·수정 요청 예시는 [상품 API 요청 파일](src/test/product-test.http)을 참고합니다. 기존 단일 옵션 요청 필드도 계속 지원합니다. 중복 상품 코드·다른 상품의 SKU는 `409`, 잘못된 입력은 `400`, 없는 상품은 `404`를 반환합니다.

실제 `.env`, 로그, 로컬 DB를 비롯한 실행 데이터용 `.runtime/`는 커밋하지 않습니다. 공통 설정 파일과 `.env.example`만 공유합니다.

## Gemini AI Stylist

The chatbot sends messages to the backend endpoint `POST /ai-stylist/chat`; the backend calls Google's Gemini Interactions API. Keep the API key on the backend only. Add these properties to the repository root `.env` file (copy `.env.example` if needed), then restart Spring Boot:

```properties
GEMINI_API_KEY=your-Google-AI-Studio-key
GEMINI_MODEL=gemini-4-hydrogen
```

Without `GEMINI_API_KEY`, the endpoint returns HTTP 503 with a setup message. Requests use `store: false`; the frontend sends recent conversation turns with each message.

### 쇼핑몰 DB 상품 추천

`POST /ai-stylist/chat`은 재고가 있는 DB 옵션의 상품명·분류·가격·색상·사이즈·핏·스타일/상황/계절 태그를 Gemini에 전달합니다. 기존 질문/대화 입력은 유지하며, 응답은 `reply`와 `recommendations[]`입니다. 각 추천에는 `productId`, `variantId`, `sku`, `productName`, `price`, `currency`, `color`, `size`, `stockQuantity`, `imageUrl`이 포함됩니다.

Gemini는 후보의 옵션 ID를 최대 4개 선택하고, 백엔드는 후보 ID와 최신 재고를 검증해 DB 값으로 카드를 만듭니다. 같은 상품은 중복 표시하지 않습니다. 추천 중 품절되거나 존재하지 않는 옵션을 선택하면 오류로 처리하며, 조건에 맞는 추천이 없으면 빈 추천 배열을 반환할 수 있습니다. 화면 오른쪽의 고정 코디 예시는 실제 상품 카드로 대체했습니다.

현재 소규모 카탈로그에서는 재고 옵션을 최대 100개까지 한 번의 Gemini 요청에 전달합니다. 상품 수가 증가하면 조건 검색으로 후보를 줄이는 기능이 필요합니다. 예산·스타일 등 자연어 조건의 판단은 Gemini가 담당하므로 복잡한 조건의 정확성은 별도 검증이 필요합니다. 사진·날씨·회원 옷장·유사도 검색은 이번 구현에 포함되지 않습니다.

관련 백엔드 회귀 테스트는 `ProductRecommendationServiceTest`, 브라우저 테스트는 `cd frontend` 후 `npm run test:e2e -- ai-stylist.spec.js`로 실행합니다. 브라우저 테스트에는 실행 중인 로컬 DB/백엔드가 필요하고 Gemini 응답은 모의 처리합니다.
