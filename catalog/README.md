# 전달받은 상품 카탈로그

`상품이미지 및 데이터.zip`의 원본 JSON을 보관합니다. `catalog_bundle.json`을 등록 도구의 기준 데이터로 사용하며, 원본의 `imageUrl: null`은 유지합니다. 실제 URL이 들어간 JSON과 SQL은 실행 시 `.runtime/catalog-imports/`에 생성합니다.

- 공통 상품 50개, 옵션 53개, 이미지 53장, 초기 재고 합계 530
- 색상별 카드 식별자: `productCode::color`
- 의류 옵션: `M / ALPHA`, 신발 옵션: `250 / MM`
- `schema/`: 전달받은 JSON 스키마·데이터 사전·설계 결정
- `vocabulary.json`: 분류·속성 코드
- `legacy_sku_mapping.json`: 원본 SKU와 공통 상품 연결

이미지 원본은 중복 저장하지 않고 `src/main/resources/static/catalog53/`에 보관합니다. 원본 JSON의 `images/TOP001.png` 같은 경로는 등록 도구가 이 폴더에 대응시켜 SHA-256을 검증합니다.

가격·재고·이미지·스타일 정보는 전달된 데모 카탈로그 값입니다. 이미지와 속성의 출처 설명은 `aiMetadata.provenance`와 `visualMetadata.assetSource`에 유지했습니다.

등록·검증 방법은 [카탈로그 안내](../docs/catalog.md)를 참고합니다.
