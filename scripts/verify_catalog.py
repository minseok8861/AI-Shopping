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
        cards = get_json(base + "/products")
        expected_keys = {v["productCode"] + "::" + v["color"] for v in source["variants"]}
        require(len(cards) == 53 and len({c["id"] for c in cards}) == 50, "Expected 50 products and 53 color cards.")
        require({c["candidateKey"] for c in cards} == expected_keys, "Candidate identities differ from the source catalog.")
        require(sum(o["stockQuantity"] for c in cards for o in c["options"]) == 530, "Expected initial stock total 530.")
        require(len({o["sku"] for c in cards for o in c["options"]}) == 53, "Expected 53 distinct SKUs.")
        require(sum(c["gender"] == "WOMEN" for c in cards) == 11, "Expected 11 WOMEN-only cards.")
        print("PASS: 50 products, 53 color cards/SKUs, stock 530 and 11 WOMEN-only cards")
        for card in cards:
            asset = assets[card["imageKey"]]
            require(card["imageUrl"].endswith("/" + asset["imageFile"].split("/")[-1]), "Image URL/asset mismatch.")
            with urlopen(card["imageUrl"], timeout=15) as response:
                require(response.headers.get_content_type() == "image/png", "Expected PNG response.")
                digest = hashlib.sha256(response.read()).hexdigest()
            require(digest == asset["sha256"], "HTTP image SHA-256 mismatch: " + card["imageKey"])
        print("PASS: all 53 stored image URLs return PNG files matching the original SHA-256 hashes")
        for product_id in {c["id"] for c in cards}:
            detail = get_json(base + "/products/" + str(product_id))
            require(detail["colors"] and "styleTags" in detail["aiMetadata"], "Missing detail colors or metadata.")
        require(len(get_json(base + "/products/candidates?category=TOP&size=M&sizeUnit=ALPHA")) == 15, "Clothing candidate count mismatch.")
        require(len(get_json(base + "/products/candidates?category=SHOES&size=250&sizeUnit=MM")) == 8, "Shoe candidate count mismatch.")
        page = get_json(base + "/products/filter?page=0&pageSize=10&sort=priceAsc")
        require(page["totalElements"] == 53 and len(page["content"]) == 10, "Pagination must count color cards.")
        prices = [c["price"] for c in page["content"]]
        require(prices == sorted(prices), "Price sorting failed.")
        print("PASS: all 50 details, clothing/shoe candidate filters and paginated price sorting")
    except (ValueError, KeyError, TypeError, OSError, URLError) as error:
        parser.error(str(error))


if __name__ == "__main__":
    main()
