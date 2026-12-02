package com.example.aishopping.product;

import static org.junit.jupiter.api.Assertions.*;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProductCatalogIntegrationTest {
  @Autowired ProductService service;
  @Autowired ProductRepository products;
  @Autowired ProductVariantRepository variants;
  @Autowired ObjectMapper mapper;
  @Value("${local.server.port}") int port;

  @BeforeEach
  void cleanCatalog() {
    variants.deleteAllInBatch();
    products.deleteAllInBatch();
  }

  private HttpResponse<String> http(String method, String route, String body) throws Exception {
    var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + route));
    if (body != null) builder.header("Content-Type", "application/json");
    try (var client = HttpClient.newHttpClient()) {
      var request = builder.method(method, body == null
          ? HttpRequest.BodyPublishers.noBody()
          : HttpRequest.BodyPublishers.ofString(body)).build();
      return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
  }

  private JsonNode sourceRequests() throws Exception {
    return mapper.readTree(Files.readString(Path.of("catalog/catalog_bundle.json")));
  }

  private JsonNode requestFixture() throws Exception {
    try (var input = getClass().getResourceAsStream("/catalog/product_requests.json")) {
      assertNotNull(input);
      return mapper.readTree(input);
    }
  }

  private void seedCatalog() throws Exception {
    for (JsonNode request : requestFixture()) {
      service.createProduct(mapper.treeToValue(request, ProductRequestDto.class));
    }
  }

  private ProductRequestDto firstRequest() throws Exception {
    return mapper.treeToValue(requestFixture().get(0), ProductRequestDto.class);
  }

  @Test
  void importsFiftyProductsAndFiftyThreeVariantsWithOriginalMetadata() throws Exception {
    seedCatalog();

    assertEquals(50, products.count());
    assertEquals(53, variants.count());
    assertEquals(530, variants.findAll().stream().mapToInt(ProductVariant::getStockQuantity).sum());
    assertEquals(50, service.getProducts().size());
    assertTrue(products.findAll().stream().allMatch(product ->
        product.getAiMetadata() != null && product.getAiMetadata().size() > 0));
    assertEquals(50, sourceRequests().get("products").size());
    assertEquals(53, sourceRequests().get("assets").size());

    var response = mapper.readTree(http("GET", "/products", null).body());
    assertEquals(50, response.size());
    assertTrue(response.get(0).has("aiMetadata"));
    assertTrue(response.get(0).has("variants"));
    assertFalse(response.get(0).has("colors"));
  }

  @Test
  void mainProductAndFilterApiExposeAllVariantsAndMetadata() throws Exception {
    seedCatalog();
    var all = mapper.readTree(http("GET", "/products", null).body());
    JsonNode multiOptionProduct = null;
    for (JsonNode product : all) {
      if (product.get("variants").size() > 1) {
        multiOptionProduct = product;
        break;
      }
    }
    assertNotNull(multiOptionProduct);
    long id = multiOptionProduct.get("id").asLong();

    var detailResponse = http("GET", "/products/" + id, null);
    assertEquals(200, detailResponse.statusCode());
    var detail = mapper.readTree(detailResponse.body());
    assertEquals(multiOptionProduct.get("variants").size(), detail.get("variants").size());
    assertTrue(detail.get("variants").get(0).has("sku"));
    assertTrue(detail.get("variants").get(0).has("visualMetadata"));

    var filtered = mapper.readTree(http("GET",
        "/products/filter?category=TOP&gender=MEN&size=M&inStock=true&page=0&pageSize=100&sort=latest",
        null).body());
    assertTrue(filtered.get("totalElements").asInt() > 0);
    for (JsonNode product : filtered.get("content")) {
      assertTrue(product.get("gender").asText().equals("UNISEX")
          || product.get("gender").asText().equals("MEN"));
      assertEquals("TOP", product.get("category").asText());
      assertTrue(java.util.stream.StreamSupport.stream(product.get("variants").spliterator(), false)
          .anyMatch(option -> option.get("size").asText().equals("M")
              && option.get("stockQuantity").asInt() > 0));
    }
  }

  @Test
  void filtersKeepLengthSleeveNecklineFitPatternAndPriceFields() throws Exception {
    seedCatalog();
    var filtered = mapper.readTree(http("GET",
        "/products/filter?length=REGULAR&sleeveLength=SHORT&neckline=CREW_NECK&fit=RELAXED&pattern=SOLID&minPrice=10000&maxPrice=50000&pageSize=100",
        null).body());
    assertTrue(filtered.get("totalElements").asInt() > 0);
    for (JsonNode product : filtered.get("content")) {
      assertEquals("REGULAR", product.get("length").asText());
      assertEquals("SHORT", product.get("sleeveLength").asText());
      assertEquals("CREW_NECK", product.get("neckline").asText());
      assertEquals("RELAXED", product.get("fit").asText());
      assertEquals("SOLID", product.get("pattern").asText());
      assertTrue(product.get("price").asInt() >= 10000 && product.get("price").asInt() <= 50000);
    }
  }

  @Test
  void bulkUpdateUsesSkuToKeepExistingVariantIdsAndRemoveOmittedOptions() throws Exception {
    ProductRequestDto original = firstRequest();
    ProductResponseDto created = service.createProduct(original);
    var existing = variants.findAll().stream().filter(v -> v.getProduct().getId().equals(created.getId()))
        .toList();
    assertFalse(existing.isEmpty());
    Long keptId = existing.get(0).getId();

    original.setVariants(java.util.List.of(original.getVariants().get(0)));
    original.setPrice(original.getPrice() + 1000);
    var updated = service.updateProduct(created.getId(), original);
    assertEquals(original.getPrice(), updated.getPrice());
    assertEquals(1, variants.findByProductId(created.getId()).size());
    assertEquals(keptId, variants.findByProductId(created.getId()).get(0).getId());
  }

  @Test
  void bulkUpdatePersistsNewColorAndSizeOptionsToDatabase() throws Exception {
    ProductRequestDto request = null;
    for (JsonNode entry : requestFixture()) {
      if ("PRD-TOP001".equals(entry.get("productCode").asText())) {
        request = mapper.treeToValue(entry, ProductRequestDto.class);
        break;
      }
    }
    assertNotNull(request);
    var whiteM = request.getVariants().get(0);
    var charcoalM = request.getVariants().get(1);
    var whiteL = new VariantRequestDto(
        "TOP001-WHITE-L", whiteM.displayName(), whiteM.color(), "L", whiteM.sizeUnit(),
        whiteM.stockQuantity(), whiteM.imageKey(), whiteM.imageUrl(), whiteM.imageSha256(),
        whiteM.visualMetadata());

    request.setVariants(java.util.List.of(whiteM));
    ProductResponseDto created = service.createProduct(request);
    assertEquals(1, variants.findByProductId(created.getId()).size());

    request.setVariants(java.util.List.of(whiteM, charcoalM, whiteL));
    ProductResponseDto updated = service.updateProduct(created.getId(), request);

    var savedOptions = variants.findByProductId(created.getId());
    assertEquals(3, savedOptions.size());
    assertEquals(3, updated.getVariants().size());
    assertTrue(updated.getVariants().stream().allMatch(option -> option.getId() != null));
    assertEquals(java.util.Set.of("TOP001", "TOP002", "TOP001-WHITE-L"),
        savedOptions.stream().map(ProductVariant::getSku).collect(java.util.stream.Collectors.toSet()));

    var detail = mapper.readTree(http("GET", "/products/" + created.getId(), null).body());
    assertEquals(3, detail.get("variants").size());
    assertEquals(java.util.Set.of("TOP001", "TOP002", "TOP001-WHITE-L"),
        java.util.stream.StreamSupport.stream(detail.get("variants").spliterator(), false)
            .map(option -> option.get("sku").asText()).collect(java.util.stream.Collectors.toSet()));
  }

  @Test
  void duplicateProductCodeAndSkuAreRejected() throws Exception {
    ProductRequestDto request = firstRequest();
    service.createProduct(request);
    var duplicate = http("POST", "/products", mapper.writeValueAsString(request));
    assertEquals(409, duplicate.statusCode(), duplicate.body());
    assertEquals(1, products.count());
  }

  @Test
  void legacySingleVariantRequestAndCrudRemainAvailable() throws Exception {
    String body = """
        {"productCode":"PRD-LEGACY-TEST","productName":"legacy item","category":"TOP",
         "subCategory":"T_SHIRT","gender":"UNISEX","price":19000,"currency":"KRW",
         "pattern":"SOLID","color":"BLACK","size":"M","sizeUnit":"ALPHA",
         "stockQuantity":4,"imageUrl":"http://localhost/catalog53/TOP001.png"}
        """;
    var created = http("POST", "/products", body);
    assertEquals(200, created.statusCode(), created.body());
    var response = mapper.readTree(created.body());
    assertEquals(1, response.get("variants").size());
    long id = response.get("id").asLong();
    assertEquals(200, http("GET", "/products/" + id, null).statusCode());
    assertEquals(200, http("DELETE", "/products/" + id, null).statusCode());
    assertEquals(0, products.count());
  }

  @Test
  void allFiftyThreeStaticImagesMatchSourceSha256OverHttp() throws Exception {
    var assets = sourceRequests().get("assets");
    try (var client = HttpClient.newHttpClient()) {
      for (JsonNode asset : assets) {
        String fileName = Path.of(asset.get("imageFile").asText()).getFileName().toString();
        var response = client.send(HttpRequest.newBuilder(URI.create(
            "http://localhost:" + port + "/catalog53/" + fileName)).GET().build(),
            HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200, response.statusCode(), fileName);
        assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("image/png"));
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(response.body()));
        assertEquals(asset.get("sha256").asText(), hash, fileName);
      }
    }
  }

  @Test
  void memberSignupLoginSessionIsUnaffectedByCatalogImport() throws Exception {
    String name = "catalog" + UUID.randomUUID().toString().substring(0, 8);
    String email = name + "@example.com";
    var signup = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/member/signup"))
        .header("Content-Type", "application/x-www-form-urlencoded")
        .POST(HttpRequest.BodyPublishers.ofString(
            "name=" + name + "&email=" + email + "&password=password123&password2=password123"))
        .build();
    try (var client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build()) {
      assertEquals(200, client.send(signup, HttpResponse.BodyHandlers.ofString()).statusCode());
      var login = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/login"))
          .header("Content-Type", "application/x-www-form-urlencoded")
          .POST(HttpRequest.BodyPublishers.ofString("username=" + name + "&password=password123"))
          .build();
      assertEquals(202, client.send(login, HttpResponse.BodyHandlers.ofString()).statusCode());
      var me = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/member/me"))
          .GET().build(), HttpResponse.BodyHandlers.ofString());
      assertEquals(200, me.statusCode(), me.body());
      var member = mapper.readTree(me.body());
      assertEquals(name, member.get("name").asText());
      assertEquals(email, member.get("email").asText());
    }
  }
}
