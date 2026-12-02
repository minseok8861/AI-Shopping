"""Validate supplied catalog assets and generate import files; never connects to a DB.

Adapted from the handoff's prepare_image_urls.py and tools/export_seed.py.
Uses only the Python standard library.
"""

import argparse
import copy
import hashlib
import json
from pathlib import Path
import re
from urllib.parse import quote, urlsplit


ROOT = Path(__file__).resolve().parents[1]
PRODUCT_FIELDS = {
    "productCode": "product_code", "productName": "product_name",
    "category": "category", "subCategory": "sub_category", "gender": "gender",
    "price": "price", "currency": "currency", "pattern": "pattern", "fit": "fit",
    "length": "length", "sleeveLength": "sleeve_length", "neckline": "neckline",
    "aiMetadata": "ai_metadata",
}
VARIANT_FIELDS = {
    "sku": "sku", "displayName": "display_name", "color": "color", "size": "size",
    "sizeUnit": "size_unit", "stockQuantity": "stock_quantity", "imageKey": "image_key",
    "imageUrl": "image_url", "imageSha256": "image_sha256", "visualMetadata": "visual_metadata",
}


def image_base_url(value):
    base = value.rstrip("/")
    try:
        url = urlsplit(base)
        _ = url.port
        valid = (url.scheme in ("http", "https") and url.hostname and not url.username
                 and not url.password and not url.query and not url.fragment
                 and not any(c.isspace() for c in base) and "\\" not in base)
    except ValueError:
        valid = False
    if not valid:
        raise ValueError("Use an HTTP(S) image directory URL without credentials, query, fragment or whitespace.")
    return base


def validate_catalog(bundle, image_dir):
    if bundle.get("schemaVersion") != "2.0.0":
        raise ValueError("Expected catalog schemaVersion 2.0.0.")
    products, variants, assets = bundle["products"], bundle["variants"], bundle["assets"]
    if (len(products), len(variants), len(assets)) != (50, 53, 53):
        raise ValueError("Expected 50 products, 53 variants and 53 images.")
    product_map = {p["productCode"]: p for p in products}
    asset_map = {a["imageKey"]: a for a in assets}
    if (len(product_map) != 50 or len(asset_map) != 53
            or len({v["sku"] for v in variants}) != 53
            or len({a["imageFile"] for a in assets}) != 53):
        raise ValueError("Duplicate product code, SKU, image key or image file.")
    root = image_dir.resolve()
    for asset in assets:
        if not re.fullmatch(r"images/[A-Z0-9]+\.png", asset["imageFile"]):
            raise ValueError("Invalid image path: " + asset["imageFile"])
        path = (root / Path(asset["imageFile"]).name).resolve()
        if not path.is_relative_to(root) or not path.is_file():
            raise ValueError("Missing or invalid image: " + asset["imageFile"])
        if hashlib.sha256(path.read_bytes()).hexdigest() != asset["sha256"]:
            raise ValueError("Image SHA-256 mismatch: " + asset["imageKey"])
    combinations, used_products, used_assets = set(), set(), set()
    for variant in variants:
        asset = asset_map.get(variant["imageKey"])
        if variant["productCode"] not in product_map or asset is None:
            raise ValueError("Unknown product or image for SKU: " + variant["sku"])
        if (variant["imageSha256"] != asset["sha256"]
                or any(variant[key] != asset[key] for key in ("productCode", "color", "sku"))):
            raise ValueError("Variant/image identity mismatch: " + variant["sku"])
        combination = tuple(variant[k] for k in ("productCode", "color", "sizeUnit", "size"))
        if combination in combinations:
            raise ValueError("Duplicate color/size option: " + variant["sku"])
        combinations.add(combination)
        used_products.add(variant["productCode"])
        used_assets.add(variant["imageKey"])
    if used_products != product_map.keys() or used_assets != asset_map.keys():
        raise ValueError("Every source product and image must have an option.")


def sql_value(value):
    if value is None:
        return "NULL"
    if isinstance(value, int) and not isinstance(value, bool):
        return str(value)
    if isinstance(value, dict):
        return sql_value(json.dumps(value, ensure_ascii=False, separators=(",", ":"))) + "::jsonb"
    if isinstance(value, str):
        return "'" + value.replace("'", "''") + "'"
    raise ValueError("Unsupported SQL value type: " + type(value).__name__)


def identity_guard(variants):
    fields = ("productCode", "sku", "color", "size", "sizeUnit", "imageKey", "imageSha256")
    rows = ",\n".join("    (" + ",".join(sql_value(v[k]) for k in fields) + ")" for v in variants)
    tag = "$catalog_identity$"
    while tag in rows:
        tag = tag[:-1] + "_safe$"
    return "\n".join([
        "DO " + tag, "BEGIN", "  IF EXISTS (", "    SELECT 1 FROM (VALUES", rows,
        "    ) expected(product_code,sku,color,size,size_unit,image_key,image_sha256)",
        "    LEFT JOIN public.product p ON p.product_code=expected.product_code",
        "    LEFT JOIN public.product_variant v ON v.sku=expected.sku",
        "    WHERE v.id IS NULL OR p.id IS NULL OR v.product_id IS DISTINCT FROM p.id",
        "       OR v.color IS DISTINCT FROM expected.color OR v.size IS DISTINCT FROM expected.size",
        "       OR v.size_unit IS DISTINCT FROM expected.size_unit",
        "       OR v.image_key IS DISTINCT FROM expected.image_key",
        "       OR v.image_sha256 IS DISTINCT FROM expected.image_sha256",
        "  ) THEN RAISE EXCEPTION 'Catalog identity mismatch; all changes rolled back'; END IF;",
        "END;", tag + ";",
    ])


def generate(bundle, base, output_dir):
    bundle = copy.deepcopy(bundle)
    asset_map = {a["imageKey"]: a for a in bundle["assets"]}
    for variant in bundle["variants"]:
        filename = Path(asset_map[variant["imageKey"]]["imageFile"]).name
        variant["imageUrl"] = base + "/" + quote(filename)
    requests = []
    for product in bundle["products"]:
        request = copy.deepcopy(product)
        request["variants"] = [
            {key: value for key, value in v.items() if key != "productCode"}
            for v in bundle["variants"] if v["productCode"] == product["productCode"]
        ]
        requests.append(request)
    # Each file is independently atomic. ON_ERROR_STOP makes psql close/roll back on failure.
    header = ["BEGIN;", "SET LOCAL standard_conforming_strings = on;", "SET LOCAL search_path = public, pg_catalog;",
              "SELECT pg_advisory_xact_lock(418927301);"]
    seed = ["-- Initial import; existing prices, stock and URLs are preserved.", *header]
    for product in bundle["products"]:
        seed.append("INSERT INTO public.product (" + ",".join(PRODUCT_FIELDS.values()) + ") VALUES ("
                    + ",".join(sql_value(product[k]) for k in PRODUCT_FIELDS)
                    + ") ON CONFLICT (product_code) DO NOTHING;")
    for variant in bundle["variants"]:
        product_id = "(SELECT id FROM public.product WHERE product_code=" + sql_value(variant["productCode"]) + ")"
        seed.append("INSERT INTO public.product_variant (product_id," + ",".join(VARIANT_FIELDS.values())
                    + ") VALUES (" + product_id + "," + ",".join(sql_value(variant[k]) for k in VARIANT_FIELDS)
                    + ") ON CONFLICT (sku) DO NOTHING;")
    seed.extend([identity_guard(bundle["variants"]), "COMMIT;"])
    updates = ["-- Explicit URL-only update; price, stock and metadata remain unchanged.", *header,
               identity_guard(bundle["variants"])]
    for variant in bundle["variants"]:
        updates.append("UPDATE public.product_variant SET image_url=" + sql_value(variant["imageUrl"])
                       + ",updated_at=CURRENT_TIMESTAMP WHERE sku=" + sql_value(variant["sku"]) + ";")
    updates.append("COMMIT;")
    output_dir.mkdir(parents=True, exist_ok=False)
    for filename, data in (("catalog_bundle_with_urls.json", bundle), ("product_requests_with_urls.json", requests),
                           ("image_urls.json", {v["imageKey"]: v["imageUrl"] for v in bundle["variants"]})):
        (output_dir / filename).write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    (output_dir / "02_seed_with_urls.sql").write_text("\n".join(seed) + "\n", encoding="utf-8")
    (output_dir / "04_update_existing_image_urls.sql").write_text("\n".join(updates) + "\n", encoding="utf-8")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--catalog-file", type=Path, default=ROOT / "catalog/catalog_bundle.json")
    parser.add_argument("--image-dir", type=Path, default=ROOT / "src/main/resources/static/catalog53")
    parser.add_argument("--image-base-url", default="http://localhost:8080/catalog53")
    parser.add_argument("--output-dir", type=Path, required=True)
    args = parser.parse_args()
    try:
        if args.output_dir.exists():
            raise ValueError("Output directory already exists; choose a new directory.")
        base = image_base_url(args.image_base_url)
        bundle = json.loads(args.catalog_file.read_text(encoding="utf-8"))
        validate_catalog(bundle, args.image_dir)
        generate(bundle, base, args.output_dir)
    except (ValueError, KeyError, OSError, TypeError) as error:
        parser.error(str(error))
    print("Verified 50 products, 53 variants and 53 image SHA-256 hashes.")
    print("Created import files in: " + str(args.output_dir))


if __name__ == "__main__":
    main()
