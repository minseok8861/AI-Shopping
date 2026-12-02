# AI Shopping

Java 21, Spring Boot 4.1.0, PostgreSQL과 React/Vite를 사용하는 프로젝트입니다.

## 로컬 환경 설정

현재는 카탈로그 연동의 1단계인 환경 설정까지 반영된 상태입니다. DB 생성·스키마 초기화는 3단계, 상품 데이터·이미지 등록은 4단계에서 추가합니다. 아래 실행 명령은 현재 코드에 맞는 테이블이 준비된 DB를 전제로 합니다.

필요한 도구는 JDK 21, PostgreSQL, Node.js와 npm입니다. Gradle은 저장소의 Wrapper를 사용합니다.

저장소 루트에서 실행합니다.

```powershell
Copy-Item .env.example .env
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

DB와 계정은 미리 생성돼 있어야 합니다. `ddl-auto=validate`는 기존 테이블 구조를 확인하며 테이블을 생성하거나 변경하지 않습니다. 아직 스키마가 준비되지 않은 DB에서는 기동이 실패합니다.

프론트엔드는 별도 터미널에서 실행합니다.

```powershell
Set-Location frontend
npm ci
npm run dev
```

프론트엔드 주소는 `http://localhost:3000`, 기본 백엔드 주소는 `http://localhost:8080`입니다. 현재 프론트엔드의 회원 API 주소와 백엔드 CORS는 이 주소를 기준으로 하므로, 화면과 함께 실행할 때는 기본 포트를 사용합니다. 상품 화면의 실제 API 연동은 5단계에서 반영합니다.

## 검증

DB 없이 실행할 수 있는 기존 회원 서비스 단위 테스트:

```powershell
.\gradlew.bat test --tests 'com.example.aishopping.member.MemberServiceTest'
```

현재 전체 테스트의 `contextLoads`는 DB 연결을 요구합니다. DB와 분리된 H2 상품 통합 테스트 환경은 2단계에서 추가합니다.

실제 `.env`, 로그, 로컬 DB를 비롯한 실행 데이터용 `.runtime/`는 커밋하지 않습니다. 공통 설정 파일과 `.env.example`만 공유합니다.
