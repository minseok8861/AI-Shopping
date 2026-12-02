# ONDO 프론트엔드

React 19와 Vite를 사용합니다. main의 도도 챗봇 화면과 진입 링크를 유지하고, 상품 화면은 main 상품 API 응답의 `variants`를 프론트에서 색상별 카드와 사이즈별 옵션으로 묶어 표시합니다.

## 실행

저장소 루트의 [DB 안내](local-database.md)에 따라 PostgreSQL을 시작하고, 카탈로그를 등록한 백엔드를 먼저 실행합니다.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
.\gradlew.bat bootRun --args='--spring.profiles.active=local'
```

별도 터미널에서:

```powershell
Set-Location frontend
npm ci
npm run dev
```

기존과 동일하게 프론트는 `http://localhost:3000`, 백엔드는 `http://localhost:8080`을 사용합니다. 검증 환경은 Node.js 24.22.2와 npm 11.19.1입니다.

API 주소를 바꿀 때만 `frontend/.env.example`을 `frontend/.env.local`로 복사하고 `VITE_API_BASE_URL`을 지정한 뒤 Vite를 재시작합니다. 기본값은 `http://localhost:8080`입니다. 상품·회원 요청에 공통으로 적용합니다. 이미지 주소는 DB에 저장돼 있으므로 [이미지 URL 갱신 절차](catalog.md)도 따라야 합니다. 다른 프론트 주소를 사용한다면 백엔드 CORS 설정도 필요합니다. 프론트 환경변수에는 비밀번호나 비밀키를 넣지 않습니다.

## 연결된 화면

- `/products`: 기존 상품 목록 UI에 DB 상품을 표시. 원래 추천순·가격 정렬 유지
- `/women/all`, `/men/all`: 성별 상품 목록. 공용 상품 포함
- `/women/top`, `/women/bottom`, `/women/outer`, `/women/dress`, `/women/shoes` 및 `/men/{분류}`: main의 TOP/BOTTOM/OUTER/DRESS/SHOES 분류에 맞춘 목록
- `/women/new`: 최근 등록된 상품 10개의 색상 카드
- `/search?q=원피스`: 입력한 검색어로 실제 상품 검색
- `/products/{id}?color=BLACK`: 선택한 색상 상세, 실제 이미지·설명·사이즈·재고
- `/cart`: 실제 SKU·옵션 ID와 이미지로 장바구니 표시, 수량·옵션 변경·삭제
- `/ai-stylist`: main의 도도 환영·채팅·추천 코디 UI. 이번 데이터 통합에서 화면과 CSS를 수정하지 않았으며 Gemini 호출은 아직 연결하지 않음
- 기존 회원가입·로그인·내 정보·로그아웃 유지

상품 목록·상세·장바구니의 기존 배치와 main의 도도 챗봇 UI를 보존합니다. WOMEN·MEN 메뉴의 ALL 및 개별 분류는 실제 URL과 카탈로그 필터로 연결했습니다. DB에서 받은 상품명·가격·이미지·색상·사이즈·재고를 연결하며, 카탈로그에 없는 브랜드·평점·리뷰 수는 임의 값 대신 `—`로 표시합니다. 할인·쿠폰 표시는 기존 조건을 유지합니다. 배송 문구는 기존 UI 문구이며 별도 배송 정책 API 값이 아닙니다.

백엔드 `GET /products`와 `GET /products/{id}`는 main의 상품 레코드와 `variants` 배열 구조를 유지합니다. 프론트는 `productCode`와 variant 색상으로 색상 카드 53개를 만들고, SKU·variant ID·사이즈 단위·재고를 각 카드의 옵션으로 매핑합니다. `GET /products/filter`의 길이·소매 길이·넥라인·핏·패턴·가격·성별·분류·색상·사이즈·재고·검색·페이지·정렬 조건은 백엔드에서 계속 사용할 수 있습니다.

같은 상품의 다른 색상은 `candidateKey`로 구분합니다. 장바구니는 SKU로 구분하며 같은 옵션을 다시 담으면 수량을 합칩니다. 재고를 초과할 수 없고, 품절 사이즈는 선택할 수 없습니다. 장바구니를 열 때 서버에서 최신 가격·재고를 다시 읽고, 재고가 줄었다면 수량을 조정합니다. 삭제·교체된 SKU는 자동으로 다른 옵션으로 바꾸지 않고 판매 종료 상태로 표시합니다.

장바구니는 현재 탭의 `sessionStorage`에 저장되므로 새로고침 뒤에도 유지됩니다. 기존 임시 상품 장바구니와 실제 SKU를 섞지 않도록 새 저장 키를 사용합니다. 계정별 서버 장바구니나 결제·주문·재고 차감은 이 연결 범위에 포함하지 않습니다. 좋아요는 현재 화면 세션에서 색상별로 유지합니다.

## 검증

백엔드 없이 실행할 수 있는 빌드·린트·단위 테스트:

```powershell
npm run build
npm run lint
npm test
```

실제 상품 50개·옵션 53개가 등록된 `localhost:8080` 백엔드를 실행한 뒤 브라우저 검증:

```powershell
npm run test:e2e
```

Playwright는 설치된 Chrome을 사용하고, 프론트가 꺼져 있으면 3000 포트에서 자동으로 시작합니다. 테스트는 실행 중인 DB에 준비된 카탈로그를 읽습니다. 회원 검증용 계정은 테스트에서 생성 후 삭제합니다. 실패·품절 응답은 브라우저에서만 모의 처리해 DB 상품은 바꾸지 않습니다.

Chrome 대신 Playwright Chromium을 사용하려면 `npx playwright install chromium`을 한 번 실행하고 `$env:PLAYWRIGHT_CHANNEL = 'chromium'`으로 지정합니다. 실패 추적과 화면 캡처는 Git에서 제외된 `test-results/`에 저장됩니다.

단위 테스트 6개는 상품 색상 매핑·실제 옵션 연결·재고 제한·SKU 병합·최신 정보 반영·잘못된 저장 데이터 처리를 확인합니다. 브라우저 테스트는 메뉴 분류·NEW·챗봇 진입과 기존 화면, 실제 이미지·성별·가격 정렬·검색·색상 옵션·장바구니·오류 재시도·품절/모바일·회원 기능을 확인합니다.

의존성 설치 시 npm은 기존 보안 경고 11건(중간 4·높음 6·치명적 1)을 보고했습니다. 이번 연결 작업에서 기존 실행 의존성 버전은 유지했으며, 해당 패키지 업데이트는 별도 검토가 필요합니다.
