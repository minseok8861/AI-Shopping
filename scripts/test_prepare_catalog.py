"""Regression checks for catalog validation and non-destructive import generation."""

import copy
import hashlib
import json
from pathlib import Path
import tempfile
import unittest

import prepare_catalog as catalog


class CatalogPreparationTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.images = self.root / "images"
        self.images.mkdir()
        self.bundle = json.loads((catalog.ROOT / "catalog/catalog_bundle.json").read_text(encoding="utf-8"))
        for asset in self.bundle["assets"]:
            content = b"\x89PNG\r\n\x1a\n" + asset["imageKey"].encode()
            (self.images / Path(asset["imageFile"]).name).write_bytes(content)
            asset["sha256"] = hashlib.sha256(content).hexdigest()
        assets = {a["imageKey"]: a for a in self.bundle["assets"]}
        for variant in self.bundle["variants"]:
            variant["imageSha256"] = assets[variant["imageKey"]]["sha256"]

    def test_generation_preserves_source_and_separates_url_updates(self):
        original = copy.deepcopy(self.bundle)
        self.bundle["products"][0]["productName"] = "O'Neil \\ shirt"
        catalog.validate_catalog(self.bundle, self.images)
        output = self.root / "ready"
        catalog.generate(self.bundle, "http://localhost:8080/catalog53", output)
        requests = json.loads((output / "product_requests_with_urls.json").read_text(encoding="utf-8"))
        self.assertEqual(50, len(requests))
        self.assertEqual(53, sum(len(p["variants"]) for p in requests))
        self.assertIsNone(self.bundle["variants"][0]["imageUrl"])
        self.assertEqual(original["variants"], self.bundle["variants"])
        seed = (output / "02_seed_with_urls.sql").read_text(encoding="utf-8")
        updates = (output / "04_update_existing_image_urls.sql").read_text(encoding="utf-8")
        self.assertIn("O''Neil \\ shirt", seed)
        self.assertIn("ON CONFLICT (sku) DO NOTHING", seed)
        self.assertNotIn("UPDATE public.product SET", updates)
        self.assertIn("image_sha256 IS DISTINCT FROM", seed)

    def test_tampered_and_missing_images_are_rejected(self):
        image = self.images / Path(self.bundle["assets"][0]["imageFile"]).name
        image.write_bytes(b"tampered")
        with self.assertRaisesRegex(ValueError, "SHA-256 mismatch"):
            catalog.validate_catalog(self.bundle, self.images)
        image.unlink()
        with self.assertRaisesRegex(ValueError, "Missing or invalid image"):
            catalog.validate_catalog(self.bundle, self.images)

    def test_traversal_and_duplicate_identities_are_rejected(self):
        self.bundle["assets"][0]["imageFile"] = "images/../../outside.png"
        with self.assertRaisesRegex(ValueError, "Invalid image path"):
            catalog.validate_catalog(self.bundle, self.images)
        self.bundle["assets"][0]["imageFile"] = "images/UNIQUE.png"
        self.bundle["variants"][1]["sku"] = self.bundle["variants"][0]["sku"]
        with self.assertRaisesRegex(ValueError, "Duplicate"):
            catalog.validate_catalog(self.bundle, self.images)

    def test_variant_image_owner_mismatch_is_rejected(self):
        self.bundle["variants"][0]["color"] = "UNEXPECTED"
        with self.assertRaisesRegex(ValueError, "identity mismatch"):
            catalog.validate_catalog(self.bundle, self.images)

    def test_invalid_base_urls_are_rejected(self):
        for base in ("file:///tmp", "https://user:password@example.com/images", "http://localhost:bad/images",
                     "https://example.com/images?q=x", "https://example.com/images#x", "https://example.com/a b"):
            with self.subTest(base=base), self.assertRaises(ValueError):
                catalog.image_base_url(base)
        self.assertEqual("http://localhost:8080/catalog53", catalog.image_base_url("http://localhost:8080/catalog53/"))


if __name__ == "__main__":
    unittest.main()
