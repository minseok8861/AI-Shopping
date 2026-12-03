"""Read-only verification of the initial catalog and every image served by the backend."""

import argparse
import hashlib
import json
from urllib.error import URLError
from urllib.request import urlopen

from prepare_catalog import ROOT, image_base_url


def require(condition, message):
    if not condition:
        raise ValueError(message)


def get_json(url):
    with urlopen(url, timeout=15) as response:
        return json.load(response)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--api-base-url", default="http://localhost:8080")
    args = parser.parse_args()
    try:
        base = image_base_url(args.api_base_url)
        source = json.loads((ROOT / "catalog/catalog_bundle.json").read_text(encoding="utf-8"))
        assets = {a["imageKey"]: a for a in source["assets"]}
        products = get_json(base + "/products")
        variants = [variant for product in products for variant in product["variants"]]
        source_products = {p["productCode"]: p for p in source["products"]}
        source_variants = {v["sku"]: v for v in source["variants"]}
        require(len(products) == 50 and len({p["id"] for p in products}) == 50, "Expected 50 product records.")
        require(len(variants) == 53, "Expected 53 product variants.")
        require(sum(v["stockQuantity"] for v in variants) == 530, "Expected initial stock total 530.")
        require(len({v["sku"] for v in variants}) == 53, "Expected 53 distinct SKUs.")
        require(len({(p["productCode"], v["color"]) for p in products for v in p["variants"]}) == 53,
                "Expected 53 product/color cards.")
        require(sum(p["gender"] == "WOMEN" for p in products) == 11, "Expected 11 WOMEN-only products.")
        for product in products:
            original = source_products[product["productCode"]]
            for field in ("productName", "category", "subCategory", "gender", "price", "currency",
                          "pattern", "fit", "length", "sleeveLength", "neckline", "aiMetadata"):
                require(product.get(field) == original.get(field),
                        "Product source field mismatch: " + product["productCode"] + ":" + field)
            for variant in product["variants"]:
                original_variant = source_variants[variant["sku"]]
                for field in ("displayName", "color", "size", "sizeUnit", "stockQuantity", "imageKey",
                              "visualMetadata"):
                    require(variant.get(field) == original_variant.get(field),
                            "Variant source field mismatch: " + variant["sku"] + ":" + field)
        print("PASS: 50 products, 53 variants/color cards, stock 530 and 11 WOMEN-only products")
        print("PASS: product attributes, aiMetadata and visualMetadata match the source catalog")
        for variant in variants:
            asset = assets[variant["imageKey"]]
            require(variant["imageUrl"].endswith("/" + asset["imageFile"].split("/")[-1]), "Image URL/asset mismatch.")
            with urlopen(variant["imageUrl"], timeout=15) as response:
                require(response.headers.get_content_type() == "image/png", "Expected PNG response.")
                digest = hashlib.sha256(response.read()).hexdigest()
                require(digest == asset["sha256"], "HTTP image SHA-256 mismatch: " + variant["imageKey"])
        print("PASS: all 53 stored image URLs return PNG files matching the original SHA-256 hashes")
        for product_id in {p["id"] for p in products}:
            detail = get_json(base + "/products/" + str(product_id))
            require(detail["variants"] and "styleTags" in detail["aiMetadata"], "Missing detail variants or metadata.")
        expected_top = {p["productCode"] for p in source["products"] if p["category"] == "TOP"
                        and any(v["productCode"] == p["productCode"] and v["size"] == "M" for v in source["variants"])}
        expected_shoes = {p["productCode"] for p in source["products"] if p["category"] == "SHOES"
                          and any(v["productCode"] == p["productCode"] and v["size"] == "250" for v in source["variants"])}
        top = get_json(base + "/products/filter?category=TOP&size=M&inStock=true&pageSize=100")
        shoes = get_json(base + "/products/filter?category=SHOES&size=250&inStock=true&pageSize=100")
        require({p["productCode"] for p in top["content"]} == expected_top, "Clothing variant filter mismatch.")
        require({p["productCode"] for p in shoes["content"]} == expected_shoes, "Shoe variant filter mismatch.")
        page = get_json(base + "/products/filter?page=0&pageSize=10&sort=priceAsc")
        require(page["totalElements"] == 50 and len(page["content"]) == 10, "Pagination must count products.")
        prices = [c["price"] for c in page["content"]]
        require(prices == sorted(prices), "Price sorting failed.")
        print("PASS: all 50 details, size-aware clothing/shoe filters and paginated price sorting")
    except (ValueError, KeyError, TypeError, OSError, URLError) as error:
        parser.error(str(error))


if __name__ == "__main__":
    main()
