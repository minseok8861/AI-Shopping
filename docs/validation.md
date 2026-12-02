# 상품 카탈로그 연동 검증 기록

2026-12-02의 1~5단계 구현 검증을 정리한 기록입니다. 최초 연동 완료 코드 기준은 `7d051f1`이며, 6단계는 문서 정리와 링크·명령문 점검입니다. 6단계 문서 변경 시에는 서버를 다시 시작하거나 전체 테스트를 재실행하지 않았습니다. 이후 기존 UI 복원 검증은 아래에 별도로 기록합니다.

## 검증 환경

| 항목 | 확인한 환경 |
| --- | --- |
| 백엔드 | JDK 21.0.9 · Spring Boot 4.1.0 · Gradle Wrapper 9.5.1 |
| 실제 DB | PostgreSQL 17.6 · `127.0.0.1:55433/ai_shopping_local` |
| 프론트 도구 | Node.js 24.22.2 · npm 11.19.1 |
| 등록 도구 | Python 3.14.6, 외부 패키지 없음 |
| 실행 주소 | 프론트 `localhost:3000` → 백엔드 `localhost:8080` |
| 이미지 | 백엔드 `/catalog53/` 정적 PNG |

## 결과

| 검증 | 결과 | 확인 범위 |
| --- | --- | --- |
| 백엔드 전체 테스트 | 27개 통과 | 앱 기동 1·회원 서비스 3·상품 통합 23. 상품/옵션·중복·롤백·검색·회원 로그인·HTTP 이미지 해시 |
| Python 등록 도구 테스트 | 5개 통과 | 원본 유지·SQL 생성·누락/변조 이미지·경로/중복·이미지 소유 정보·잘못된 URL 거부 |
| PostgreSQL 스키마 회귀 검증 | 7개 시나리오 통과 | 빈 DB·재실행 보존·DB 제약·외부 FK 롤백·구형 구조 거부·명시적 교체 시 회원 보존·실제 백업 복원 |
| PostgreSQL 등록 회귀 검증 | 4개 시나리오 통과 | 최초 등록·재등록 시 가격/재고/회원 보존·URL만 변경·식별자 불일치 시 롤백 |
| 프론트 빌드 / 린트 | 통과 | `npm run build`, `npm run lint` |
| 프론트 단위 테스트 | 6개 통과 | 카드/옵션 식별자·재고 제한·SKU 병합·최신 정보·잘못된 저장 데이터 |
| Chrome 브라우저 테스트 | 6개 통과 | 실제 이미지·분류/성별·정렬/페이지·검색·장바구니·재시도·품절·모바일·기존 회원 기능 |
| 실제 DB와 백엔드 | 통과 | 일반 앱 계정으로 `ddl-auto=validate` 기동, 상품 저장·조회·삭제·JSONB·회원가입/로그인/세션 |
| 카탈로그 HTTP 검증 | 통과 | 상세 50개·이미지 URL 53개·PNG 형식/해시·의류/신발 후보·가격 정렬/페이지 |

초기 등록 데이터는 상품 50개·옵션 53개·색상 카드 53개·재고 합계 530입니다. 원본 PNG 53장을 내려받아 SHA-256 일치를 확인했습니다. 여성 전용 카드 11개, 여성 목록은 공용 포함 53개, 남성 목록은 공용 포함 42개입니다.

실제 HTTP 검증과 브라우저 테스트 후 생성한 회원·임시 상품은 정리했습니다. PostgreSQL 회귀 테스트가 만든 임시 DB도 정리했습니다. 본 카탈로그 데이터와 백업은 유지하고, 검증을 위해 시작한 서버는 종료했습니다.

## 재실행 명령

백엔드·Python은 저장소 루트, npm 명령은 `frontend` 폴더에서 실행합니다.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
.\gradlew.bat test
python scripts/test_prepare_catalog.py
```

```powershell
Set-Location frontend
npm run build
npm run lint
npm test
```

실제 카탈로그가 등록된 DB와 기본 `8080` 백엔드를 실행한 뒤:

```powershell
python scripts/verify_catalog.py
```

`frontend` 폴더에서 브라우저 테스트를 실행합니다. 프론트가 꺼져 있다면 테스트 도구가 `3000`에서 시작합니다. 이 명령이 DB나 백엔드를 시작하지는 않습니다.

```powershell
npm run test:e2e
```

실제 PostgreSQL의 초기화·등록 회귀 테스트는 로컬 DB의 `CREATEDB` 권한과 libpq 인증 정보가 있는 계정으로 실행합니다. 인증 설정은 [DB 안내](local-database.md#스키마-초기화)를 참고하며, 테스트 계정에 맞는 비밀번호를 사용합니다.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\test-local-database.ps1 -DatabaseHost 127.0.0.1 -Port 55433 -Username postgres
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\test-catalog-import.ps1 -DatabaseHost 127.0.0.1 -Port 55433 -Username postgres
```

백엔드 테스트 결과는 `build/reports/tests/test/`와 `build/test-results/test/`, Playwright 결과·화면 캡처는 `frontend/test-results/`에 생성됩니다. DB 백업과 등록 생성물은 `.runtime/`에 저장됩니다. 이 실행 산출물과 비밀번호는 커밋하지 않습니다.

## 남은 범위

- AI 추천 후보 API까지 연결했습니다. 실제 AI 대화·의도 분석·코디 생성은 추가 구현 범위입니다.
- 장바구니는 탭의 `sessionStorage`, 좋아요는 현재 프론트 세션에서 유지합니다. 계정별 서버 장바구니·주문·결제·재고 차감은 구현 범위에 포함하지 않습니다.
- 브라우저의 품절·오류 응답 테스트는 DB를 바꾸지 않도록 모의 처리했습니다. 실제 이미지·목록·상세·색상/장바구니·회원 기능은 로컬 API로 검증했습니다.
- 검증은 로컬 개발 환경 기준입니다. 외부 배포, 다른 PC의 설치 상태, 운영 부하·동시 구매는 검증하지 않았습니다.
- 초기 데이터 검증은 재고 합계 530을 기대합니다. 실제로 가격·재고를 변경한 환경을 원본으로 덮어쓰는 도구는 아닙니다.
- npm 의존성 설치에서 기존 보안 경고 11건(중간 4·높음 6·치명적 1)이 보고됐습니다. 기존 실행 의존성 업그레이드는 별도 검토가 필요합니다.

## 문서 보존

`frontend/README.md`는 원래 React + Vite 템플릿 안내와 동일하게 유지했습니다. 프로젝트 전용 안내는 [로컬 실행](local-run.md), [프론트 상세](frontend.md), [DB](local-database.md), [카탈로그](catalog.md)에 분리했습니다. 원격 푸시는 로컬 커밋과 별도 작업입니다.

6단계에서는 로컬 문서 링크 26개의 대상 파일과 PowerShell 명령 블록 33개의 문법을 점검했습니다. 명령 블록은 실행하지 않고 파서로 검사했습니다. `frontend/README.md`는 최초 기준 커밋 `d428e04`와 차이가 없음을 확인했습니다.

## 기존 UI 복원 검증

최초 `d428e04`의 홈·카테고리 메뉴·상품 목록·검색 필터·상세·장바구니 구성을 복원했습니다. 원본과의 CSS 차이는 실제 상품 이미지를 기존 이미지 칸에 표시하는 규칙이며, 백엔드·DB 스키마·카탈로그 데이터는 변경하지 않았습니다.

복원 후 프론트 빌드·린트, 단위 테스트 6개, Chrome 브라우저 테스트 6개가 통과했습니다. 브라우저에서 기존 메뉴, 상품 카드 표시, 상세 5개 탭·배송정보, 장바구니 쿠폰·브랜드별 선택·금액 내역·추천 5열/페이지, 실제 상품 이미지·색상/SKU·재고 제한·검색·회원 기능을 확인했습니다. 프론트의 12개 단위 목록 페이지와 새 메뉴 구성은 제거했으며, 백엔드 검색·페이지 API는 유지합니다.
