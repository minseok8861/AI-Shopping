# 로컬 PostgreSQL 준비

초기화 도구는 PostgreSQL 17용이며, 이미 생성된 로컬 DB에 회원·상품·옵션 테이블을 준비합니다. 초기화 직후에는 상품 목록이 비어 있습니다. 이후 [카탈로그 등록 안내](catalog.md)에 따라 상품·이미지를 연결합니다.

## DB와 계정 생성

이미 사용할 로컬 DB와 계정이 있다면 이 부분은 건너뜁니다. 새 환경에서는 PostgreSQL 관리자로 접속합니다. 경로·포트는 설치 환경에 맞게 바꿉니다.

```powershell
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -h localhost -p 5432 -U postgres -d postgres
```

psql 안에서 실행합니다. `\password`는 비밀번호를 화면에 표시하지 않고 입력받습니다.

```sql
CREATE ROLE ai_shopping_local LOGIN;
\password ai_shopping_local
CREATE DATABASE ai_shopping_local OWNER ai_shopping_local;
\q
```

루트의 `.env.example`을 `.env`로 복사하고 위 계정의 접속 정보로 수정합니다. 기존 `.env`가 있다면 그대로 사용합니다. 실행 프로필은 `local`입니다.

## 스키마 초기화

백엔드 서버를 중지한 상태에서 저장소 루트의 PowerShell에서 실행합니다. 아래 방식은 현재 터미널에서만 비밀번호를 설정하며 완료 후 지웁니다. `.env`는 Spring이 읽는 파일이므로 PostgreSQL 도구에는 별도로 인증 정보를 전달해야 합니다. 이미 `PGPASSFILE` 또는 PostgreSQL의 `pgpass.conf`를 사용한다면 비밀번호 설정 부분을 생략할 수 있습니다.

```powershell
$dbPassword = Read-Host 'ai_shopping_local DB password' -AsSecureString
$env:PGPASSWORD = [System.Net.NetworkCredential]::new('', $dbPassword).Password
try {
    powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\initialize-local-database.ps1
} finally {
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
}
```

`-ExecutionPolicy Bypass`는 위 프로세스에만 적용됩니다. 시스템 실행 정책을 변경하지 않습니다. 이미 스크립트 실행이 허용된 PowerShell에서는 `.\scripts\initialize-local-database.ps1`로 직접 실행해도 됩니다.

| 옵션 | 기본값 | 용도 |
| --- | --- | --- |
| `-DatabaseHost` | `localhost` | `localhost`, `127.0.0.1`, `::1` 지원 |
| `-Port` | `5432` | PostgreSQL 포트 |
| `-Database` | `ai_shopping_local` | `ai_shopping_local` 또는 `ai_shopping_local_...` 이름 |
| `-Username` | `ai_shopping_local` | DB 소유자 또는 테이블 생성·교체 권한이 있는 계정 |
| `-PostgresBin` | `C:\Program Files\PostgreSQL\17\bin` | PostgreSQL 실행 파일 폴더 |
| `-ReplaceCatalog` | 생략 | 기존 상품·옵션 테이블과 데이터를 삭제한 뒤 새 구조로 생성 |

호스트·포트·DB·계정은 `.env`의 JDBC 접속 정보와 일치시킵니다. 예를 들어 55433 포트에서 실행 중인 로컬 PostgreSQL은 다음처럼 지정합니다.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\initialize-local-database.ps1 -DatabaseHost 127.0.0.1 -Port 55433
```

도구는 접속 확인 → 전체 DB 백업 → 백업 형식 확인 → 단일 트랜잭션의 스키마 초기화 순서로 실행합니다. 백업은 Git에서 제외되는 `.runtime/backups/<DB>-<시각>-<고유값>.dump`에 저장됩니다. 실패 시 변경을 롤백하며 백업에 실패하면 스키마 변경을 시작하지 않습니다.

새 DB에는 `member`, `product`, `product_variant`를 생성합니다. 현재 구조에 다시 실행하면 기존 데이터를 유지합니다. `member` 테이블이 이미 있으면 계정·비밀번호·ID·컬럼을 변경하지 않습니다. 기존 테이블이 엔티티와 호환되는지는 서버의 `ddl-auto=validate`로 확인합니다.

이 동작은 [psql의 단일 트랜잭션과 오류 중단 옵션](https://www.postgresql.org/docs/17/app-psql.html), [pg_dump의 custom 형식](https://www.postgresql.org/docs/17/app-pgdump.html)을 사용합니다.

## 구형 상품 테이블 교체

기존의 `color`, `size`, `stock_quantity`가 상품 테이블에 있는 구조는 자동 변경하지 않습니다. 교체 가능한 로컬 테스트 상품인지 확인하고 서버를 중지한 뒤 다음 옵션으로 실행합니다. 인증 정보 설정 방법은 위와 같습니다.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\initialize-local-database.ps1 -ReplaceCatalog
```

매번 백업을 먼저 생성하고 `product_variant`, `product`만 순서대로 삭제합니다. 회원 테이블은 유지합니다. 장바구니·찜 등 다른 테이블이 이 테이블을 참조하면 삭제를 거부하고 앞선 변경도 롤백합니다. `CASCADE`는 사용하지 않습니다. 구형 상품의 ID는 보존되지 않으므로 외부 참조가 있는 경우 해당 데이터의 이전 방법을 먼저 정해야 합니다.

스키마의 상품·옵션 컬럼과 제약은 전달받은 SQL을 기준으로 하며, 재실행 지원을 위해 `IF NOT EXISTS`를 추가했습니다. SQL 파일은 초기화 스크립트를 통해 함께 실행합니다. `ddl-auto=update`는 테이블 분리나 기존 데이터 이전을 수행하지 않습니다.

## 백업 복원

원래 DB를 유지한 채 별도의 로컬 DB에 복원해 확인합니다. 먼저 관리자로 `CREATE DATABASE ai_shopping_local_restore OWNER ai_shopping_local;`을 실행하고, 앱 계정 인증 정보를 설정한 터미널에서 실제 백업 경로를 지정합니다.

```powershell
& 'C:\Program Files\PostgreSQL\17\bin\pg_restore.exe' --host=localhost --port=5432 --username=ai_shopping_local --dbname=ai_shopping_local_restore --no-password --exit-on-error --single-transaction --no-owner --no-acl '.runtime/backups/<실제-백업파일>.dump'
```

복원이 성공한 DB에 맞춰 `.env`의 `DB_URL`을 변경합니다. 구형 상품 구조를 복원했다면 구형 코드와 함께 사용해야 합니다. 백업은 데이터·테이블을 포함하며 DB 역할과 권한을 복원하는 용도로 사용하지 않습니다.

## PostgreSQL 회귀 검증

`scripts/test-local-database.ps1`은 임시 DB 두 개를 생성해 다음을 확인하고, 자신이 생성한 DB만 정리합니다. 실행 계정은 `postgres` DB 접속과 `CREATEDB` 권한이 필요합니다. 인증은 위와 같이 libpq 설정을 사용합니다.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\test-local-database.ps1 -DatabaseHost 127.0.0.1 -Port 55433 -Username postgres
```

- 빈 DB의 세 테이블 생성
- 재실행 시 회원·상품·옵션·JSONB 데이터 유지
- 가격·사이즈·JSONB 객체 제약 확인
- 외부 FK가 있을 때 교체 거부와 옵션 테이블 삭제 롤백
- 구형 상품의 기본 교체 거부
- 명시적 교체 후 회원 ID·이름·이메일·비밀번호 유지
- 교체 직전 백업을 다른 DB로 실제 복원

테스트 백업도 `.runtime/backups/`에 남습니다. 실제 애플리케이션의 회원·상품 데이터는 사용하지 않습니다.

## 이 PC에서 준비한 실행 환경

이 작업 환경은 기존 서버와 별도로 `.runtime/postgres`의 PostgreSQL 17.6 클러스터를 사용합니다. 현재 주소는 `127.0.0.1:55433`, DB와 앱 계정은 `ai_shopping_local`입니다. 이 환경의 `.env`에는 생성한 접속 정보를 저장했으며 Git에서 제외했습니다. 다른 PC에서는 위 DB 생성 절차부터 진행합니다.

검증 후 서버는 종료합니다. 이 PC에서 다시 실행하려면 저장소 루트에서 다음 명령으로 DB를 시작합니다.

```powershell
& 'C:\Program Files\PostgreSQL\17\bin\pg_ctl.exe' -D .runtime/postgres -l .runtime/postgres.log -o '-h 127.0.0.1 -p 55433' -w start
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
.\gradlew.bat bootRun --args='--spring.profiles.active=local'
```

백엔드를 `Ctrl+C`로 종료한 다음 DB도 종료할 수 있습니다.

```powershell
& 'C:\Program Files\PostgreSQL\17\bin\pg_ctl.exe' -D .runtime/postgres -m fast -w stop
```

스키마 검증 결과: 위 PostgreSQL 회귀 시나리오 7개 통과, 일반 앱 계정의 `ddl-auto=validate` 기동 성공, 실제 DB에서 회원가입·로그인·세션 조회와 상품 저장·후보 조회·JSONB 반환·삭제 성공. 스키마 단계의 HTTP 검증은 임시 18080 포트에서 수행했고, 생성한 회원·상품은 검증 후 삭제했습니다. 전체 상품·이미지 카탈로그는 별도 등록 도구로 관리합니다.
