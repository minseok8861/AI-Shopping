# 로컬 실행 안내

실행 순서는 PostgreSQL → 백엔드 → 프론트입니다. 화면은 `http://localhost:3000/products`, API와 이미지는 `http://localhost:8080`을 사용합니다. 아래 PowerShell 명령은 별도 표시가 없으면 저장소 루트에서 실행합니다.

## 이 PC에서 다시 실행

이 PC에는 `.runtime/postgres`의 PostgreSQL 17.6과 카탈로그 등록이 준비돼 있습니다. DB는 `127.0.0.1:55433/ai_shopping_local`이며 접속 정보는 Git에서 제외된 루트 `.env`에 있습니다. 최초 설정이나 상품 재등록을 반복할 필요는 없습니다.

터미널 1에서 DB를 시작하고 백엔드를 실행합니다. 이미 DB가 실행 중이면 시작 명령은 생략합니다.

```powershell
& 'C:\Program Files\PostgreSQL\17\bin\pg_ctl.exe' -D .runtime/postgres -l .runtime/postgres.log -o '-h 127.0.0.1 -p 55433' -w start
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
.\gradlew.bat bootRun --args='--spring.profiles.active=local'
```

터미널 2에서 프론트를 실행합니다. `npm ci`는 최초 설치 또는 잠금 파일 변경 후에 실행합니다.

```powershell
Set-Location frontend
npm ci
npm run dev
```

브라우저에서 `http://localhost:3000/women/all`을 엽니다. 기존 상품 목록 UI에 main API의 상품 데이터와 53개 색상별 카드가 표시됩니다. 상품 카드에서 상세로 이동해 사이즈를 선택하면 장바구니에 담을 수 있습니다. 상단 `AI 코디`는 main의 `/ai-stylist` 화면으로 이동합니다. `/products` 주소도 전체 목록 UI로 접근할 수 있습니다.

프론트와 백엔드는 각 터미널에서 `Ctrl+C`로 종료한 뒤 DB를 종료합니다. 종료해도 회원·상품 데이터는 유지됩니다.

```powershell
& 'C:\Program Files\PostgreSQL\17\bin\pg_ctl.exe' -D .runtime/postgres -m fast -w stop
```

## 새 PC에서 최초 설정

필요한 도구는 JDK 21, PostgreSQL 17의 서버와 명령행 도구, Node.js와 npm, Python 3.9 이상입니다. 이 프로젝트는 JDK 21.0.9, PostgreSQL 17.6, Node.js 24.22.2, npm 11.19.1, Python 3.14.6에서 검증했습니다. Gradle Wrapper를 사용하며 Python 외부 패키지는 필요하지 않습니다. 브라우저 자동 테스트에는 Chrome 또는 Playwright Chromium이 필요합니다.

1. PostgreSQL 서비스를 시작하고 [DB와 계정 생성 절차](local-database.md#db와-계정-생성)에 따라 `ai_shopping_local` 계정과 DB를 만듭니다. 새 PC의 PostgreSQL 기본 포트는 `5432` 기준입니다.
2. 루트에 `.env`가 없을 때만 예시 파일을 복사합니다.

   ```powershell
   if (-not (Test-Path -LiteralPath .env)) { Copy-Item .env.example .env }
   ```

3. `.env`의 접속 주소·계정·비밀번호를 실제 DB와 일치시킵니다. 예시 비밀번호는 실행 가능한 계정 비밀번호가 아닙니다.
4. 아래 명령으로 카탈로그를 등록합니다. 이 도구는 이미지 해시 검증, DB 백업, 스키마 초기화, 상품·옵션 등록을 순서대로 수행합니다. DB와 계정 자체는 만들지 않습니다.

   ```powershell
   $dbPassword = Read-Host 'ai_shopping_local DB password' -AsSecureString
   $env:PGPASSWORD = [System.Net.NetworkCredential]::new('', $dbPassword).Password
   try {
       powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\import-local-catalog.ps1
   } finally {
       Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
   }
   ```

5. 위의 백엔드·프론트 명령으로 실행합니다. PostgreSQL을 서비스로 사용하면 `.runtime/postgres` 시작 명령은 사용하지 않습니다.

등록 도구의 기본 접속은 `localhost:5432`, DB·계정은 `ai_shopping_local`입니다. 포트·호스트가 다르면 `-DatabaseHost`와 `-Port`, PostgreSQL 설치 폴더가 다르면 `-PostgresBin`을 지정합니다. 기존 구형 상품 테이블이 있다면 [교체 절차](local-database.md#구형-상품-테이블-교체)를 먼저 확인합니다. 회원 데이터는 보존하고, 상품 교체는 `-ReplaceCatalog`를 명시한 경우에만 수행합니다.

## 환경변수

| 변수 | 설정 위치 | 기본값 또는 필요한 값 |
| --- | --- | --- |
| `JAVA_HOME` | 백엔드 실행 터미널 | JDK 21 설치 폴더 |
| `DB_URL` | 루트 `.env` 또는 OS 환경변수 | local 기본값 `jdbc:postgresql://localhost:5432/ai_shopping_local`; 이 PC는 `127.0.0.1:55433` |
| `DB_USERNAME` | 루트 `.env` 또는 OS 환경변수 | local 기본값 `ai_shopping_local` |
| `DB_PASSWORD` | 루트 `.env` 또는 OS 환경변수 | 실제 DB 계정 비밀번호, 기본값 없음 |
| `SERVER_PORT` | 루트 `.env` 또는 OS 환경변수 | `8080` |
| `VITE_API_BASE_URL` | 필요할 때 `frontend/.env.local` | `http://localhost:8080`; 상품·회원 API 공통 |
| `PGPASSWORD` / `PGPASSFILE` | PostgreSQL 도구 실행 터미널 | 해당 DB 계정의 libpq 인증 정보 |
| `PLAYWRIGHT_CHANNEL` | 브라우저 테스트 터미널, 선택 사항 | `chrome`; 설치한 Playwright Chromium은 `chromium` |

루트 `.env`는 `local` 프로필에서만 Java properties 형식으로 읽습니다. `KEY=value`로 작성하고 `export`와 값을 감싸는 따옴표는 사용하지 않습니다. 실제 역슬래시는 `\\`로 적습니다. OS 환경변수는 `.env`보다 우선합니다. `JAVA_HOME`은 Gradle을 실행하는 터미널에서 지정합니다.

PostgreSQL 도구는 Spring의 `.env`를 자동으로 읽지 않으므로 `PGPASSWORD` 또는 비밀번호 파일로 인증합니다. 프론트 환경변수는 브라우저에 포함되므로 DB 비밀번호를 넣지 않습니다. 기본 로컬 상품 연동에는 외부 AI API 키가 필요하지 않습니다.

프론트와 백엔드 주소를 바꿀 때는 `VITE_API_BASE_URL`, DB의 이미지 URL, 백엔드 CORS를 함께 맞춥니다. 백엔드 CORS의 기본 허용 주소는 `http://localhost:3000`이므로 브라우저에서도 이 주소를 사용합니다. 주소 변경 후 Vite와 백엔드를 재시작하며, 이미지 URL은 [URL 변경 절차](catalog.md#재등록과-url-변경)로 갱신합니다.

## 동작 확인

서버 실행 후 다음 주소로 확인할 수 있습니다.

| 주소 | 확인할 내용 |
| --- | --- |
| `http://localhost:3000/products` | 카드 53개, 기존 상품 카드와 추천순·가격 정렬 |
| `http://localhost:3000/search?q=원피스` | 원피스 4개 검색 결과 |
| `http://localhost:3000/women/all` | 공용 포함 53개 |
| `http://localhost:3000/men/all` | 공용 포함 42개 |
| `http://localhost:3000/women/new` | 최근 상품 10개의 색상별 카드 |
| `http://localhost:3000/ai-stylist` | main의 도도 환영·채팅·추천 화면 (Gemini 미연결) |
| `http://localhost:8080/products` | 상품 레코드 50개, 각 상품에 `variants` 포함 |
| `http://localhost:8080/products/filter?category=TOP&size=M` | 상품 variants에 조건을 적용하는 main 필터 API |
| `http://localhost:8080/catalog53/TOP001.png` | 원본 상품 이미지 |

초기 데이터와 저장된 이미지 URL 53개를 읽기 전용으로 검증하려면 서버 실행 중 다음 명령을 사용합니다.

```powershell
python scripts/verify_catalog.py
```

전체 검증 명령과 결과는 [최종 검증 기록](validation.md)에 있습니다.

## 오류 해결

| 증상 | 확인·해결 방법 |
| --- | --- |
| JDK 21을 찾지 못함 | 설치 경로와 실행 터미널의 `JAVA_HOME` 확인 |
| DB connection refused | PostgreSQL 시작 상태와 `.env`의 호스트·포트 확인. 이 PC의 DB 포트는 `55433` |
| DB 비밀번호 오류 | 실제 계정 비밀번호, `.env`의 따옴표·역슬래시, 우선 적용되는 OS 환경변수를 확인하고 백엔드 재시작 |
| Schema-validation / 테이블·컬럼 없음 | DB를 백업하고 초기화·등록 절차 수행. 구형 상품 구조는 명시적 교체 필요. `ddl-auto=update`로 우회하지 않음 |
| 상품 목록이 0개 | 서버가 연결한 DB에 카탈로그를 등록했는지 확인. 다른 DB를 보고 있는지 `DB_URL` 비교 |
| 화면의 상품·로그인 요청 실패 | 백엔드 `8080` 실행 여부와 `VITE_API_BASE_URL` 확인. 프론트 접속 주소는 `localhost:3000` 사용 |
| 상품은 보이는데 이미지가 안 보임 | 백엔드 이미지 주소를 직접 열고 정적 파일 경로·저장된 이미지 URL 확인. 필요하면 URL 갱신 후 백엔드 재시작 |
| 포트가 이미 사용 중 | 기존 프로세스가 본인이 실행한 서버인지 확인 후 해당 터미널에서 종료하거나 충돌하지 않는 포트로 설정 |
| PowerShell 스크립트 실행이 차단됨 | 안내의 `powershell.exe -NoProfile -ExecutionPolicy Bypass -File ...` 사용. 해당 프로세스에만 적용 |
| Python 출력 폴더가 이미 존재함 | 새 `--output-dir` 지정. 생성 도구는 기존 결과를 덮어쓰지 않음 |
| Chrome을 찾지 못함 | Chrome 설치 또는 `npx playwright install chromium` 실행 후 `PLAYWRIGHT_CHANNEL=chromium` 지정 |
| 장바구니가 이전과 다름 | 실제 SKU용 새 저장 키를 사용함. 같은 탭에서 새로고침은 유지되며 계정별 서버 저장은 지원하지 않음 |

## 상세 문서

- [DB 초기화·회원 보존·백업 복원](local-database.md)
- [상품 원본·이미지 등록·URL 변경](catalog.md)
- [화면 연결·장바구니·프론트 테스트](frontend.md)
- [검증 결과와 남은 범위](validation.md)
