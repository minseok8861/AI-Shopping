# 상품 데이터와 이미지 등록

상품 원본은 `catalog/catalog_bundle.json`, PNG 53장은 `src/main/resources/static/catalog53/`에 있습니다. 백엔드 실행 후 `http://localhost:8080/catalog53/TOP001.png`처럼 접근할 수 있습니다. 별도 이미지 서버나 API 키는 필요하지 않습니다.

## 로컬 DB 등록

[DB 안내](local-database.md)에 따라 로컬 PostgreSQL과 계정을 준비합니다. 아래 도구는 이미지·메타데이터 연결과 해시를 검사한 다음 DB를 백업하고, 새 스키마에 데이터를 넣습니다. 구형 상품 테이블이 있다면 DB 안내의 교체 절차를 먼저 진행합니다.

비밀번호는 `.env`에 적은 앱 계정 비밀번호와 같습니다. `.env`는 Spring용 파일이므로 PostgreSQL 도구의 인증은 현재 터미널에서 별도로 설정합니다. `PGPASSFILE`이나 `pgpass.conf`를 사용하는 경우 비밀번호 설정 부분을 생략할 수 있습니다.

```powershell
$dbPassword = Read-Host 'ai_shopping_local DB password' -AsSecureString
$env:PGPASSWORD = [System.Net.NetworkCredential]::new('', $dbPassword).Password
try {
    powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\import-local-catalog.ps1
} finally {
    Remove-Item Env:PGPASSWORD -ErrorAction SilentlyContinue
}
```

위 명령은 `localhost:5432/ai_shopping_local`, 계정 `ai_shopping_local` 기준입니다. 이 PC에서 준비한 독립 DB는 `127.0.0.1:55433`이므로 `-DatabaseHost 127.0.0.1 -Port 55433`을 추가합니다. 나머지 접속 옵션은 DB 초기화 도구와 같습니다. Python 실행 파일은 `-PythonExecutable`로 지정할 수 있습니다.

원본 파일 생성만 하려면 DB 없이 다음 명령을 실행합니다. 출력 폴더는 새 경로여야 합니다.

```powershell
python scripts/prepare_catalog.py --image-base-url http://localhost:8080/catalog53 --output-dir .runtime/catalog-ready
```

생성 파일은 상품 등록용 `02_seed_with_urls.sql`, URL 변경용 `04_update_existing_image_urls.sql`, URL이 포함된 카탈로그·상품 요청 JSON과 이미지 URL 목록입니다. 데이터 원본과 PNG는 변경하지 않습니다.

## 재등록과 URL 변경

등록 SQL은 기존 상품 코드·SKU의 가격·재고·이미지 URL을 덮어쓰지 않습니다. 재실행해도 중복 상품을 만들지 않으며, SKU의 상품·색상·사이즈·이미지 키·해시가 다르면 해당 등록 트랜잭션을 롤백합니다. 회원 데이터도 유지합니다. 현재 DB를 원본과 같은 가격·재고로 초기화하는 도구는 아닙니다.

기존 URL이 비어 있거나 백엔드 주소가 바뀐 경우에는 URL 변경을 명시합니다. 인증 설정 방법은 위와 같습니다.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\import-local-catalog.ps1 -ImageBaseUrl http://localhost:8080/catalog53 -UpdateImageUrls
```

초기 등록과 URL 변경은 각각 별도의 트랜잭션입니다. URL 변경 단계가 실패하면 URL 변경만 롤백되며, 앞서 완료한 상품 등록은 유지됩니다. 새 환경에서는 처음부터 올바른 `-ImageBaseUrl`로 등록하면 됩니다. 다른 PC에서 접근할 때는 그 PC에서도 접근 가능한 백엔드 주소를 사용합니다.

이 도구는 로컬 호스트의 `ai_shopping_local` 또는 `ai_shopping_local_...` DB만 지원합니다. 백업과 생성 파일은 `.runtime/`에 남고 Git에서 제외됩니다. PNG는 원본 해시 검증을 위해 압축·변환 없이 저장소에 포함합니다.

## 동작 검증

DB와 기본 8080 포트의 백엔드를 실행한 뒤, 등록된 데이터와 실제 이미지 URL을 읽기 전용으로 검사합니다.

```powershell
python scripts/verify_catalog.py
```

이 검사는 초기 카탈로그의 상품 50개·카드/SKU 53개·재고 합계 530, 여성 전용 카드 11개, 상세 50개, 의류·신발 후보와 가격 정렬·페이지 응답을 확인합니다. 저장된 이미지 URL 53개를 실제로 내려받아 PNG 형식과 원본 SHA-256 일치를 확인합니다. 판매 등으로 재고를 변경한 뒤에는 초기 재고 합계 검증이 실패할 수 있습니다.

재실행 가능한 자동 검증 명령:

```powershell
python scripts/test_prepare_catalog.py
.\gradlew.bat test
```

등록 도구의 PostgreSQL 회귀 검증은 `CREATEDB` 권한이 있는 계정으로 실행합니다. 임시 DB를 생성해 등록·가격/재고/회원 보존·명시적인 URL 변경·식별자 충돌 시 롤백을 확인한 뒤 자신이 생성한 DB를 정리합니다.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\test-catalog-import.ps1 -DatabaseHost 127.0.0.1 -Port 55433 -Username postgres
```

백엔드 데이터·이미지 연결을 완료한 뒤에는 `http://localhost:3000/products`에서 연결된 상품 화면을 확인할 수 있습니다. 프론트 실행과 브라우저 검증은 [프론트 안내](frontend.md)를 참고합니다.

검증 결과: Python 검증 5개, 백엔드 테스트 27개, PostgreSQL 등록 회귀 시나리오 4개 통과. 이 PC의 로컬 DB에 상품 50개·옵션 53개·초기 재고 530을 등록했고, 기본 `localhost:8080`에서 상세 50개와 저장된 이미지 URL 53개의 PNG 형식·원본 해시 일치를 확인했습니다. 검증 후 서버는 종료하며 등록 데이터는 DB에 유지합니다.
