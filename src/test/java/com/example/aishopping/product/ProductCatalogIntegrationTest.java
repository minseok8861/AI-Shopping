package com.example.aishopping.product;

import static org.junit.jupiter.api.Assertions.*;
import static com.example.aishopping.product.CatalogDtos.*;

import java.net.URI;
import java.net.CookieManager;
import java.net.http.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProductCatalogIntegrationTest {
  @Autowired ProductService service;
  @Autowired ProductRepository products;
  @Autowired ProductVariantRepository variants;
  @Autowired ObjectMapper mapper;
  @Value("${local.server.port}") int port;

  @BeforeEach void clean(){variants.deleteAllInBatch();products.deleteAllInBatch();}

  private ProductRequestDto[] requests() throws Exception {
    try(var input=getClass().getResourceAsStream("/catalog/product_requests.json")){
      return mapper.readValue(input,ProductRequestDto[].class);
    }
  }
  private void seed() throws Exception {for(var request:requests())service.createProduct(request);}
  private ProductRequestDto tee(List<VariantRequestDto> items,int price){
    return new ProductRequestDto("PRD-TEST","기본 반팔 티셔츠","TOP","T_SHIRT","UNISEX",price,"KRW",
        "SOLID","RELAXED","REGULAR","SHORT","CREW_NECK",Map.of("styleTags",List.of("CASUAL")),items);
  }
  private VariantRequestDto option(String sku,String color,String size,int stock){
    return new VariantRequestDto(sku,color+" 기본 반팔 티셔츠",color,size,"ALPHA",stock,"IMG-"+color,null,
        "a".repeat(64),Map.of("secondaryColors",List.of()));
  }
  private Filter filter(String gender,String category,String size,String unit,Integer min,Integer max){
    return new Filter(gender,category,null,size,unit,min,max,null,null,null,null,true);
  }
  private HttpResponse<String> http(String method,String route,String body) throws Exception {
    var builder=HttpRequest.newBuilder(URI.create("http://localhost:"+port+route));
    if(body!=null)builder.header("Content-Type","application/json");
    try (var client = HttpClient.newHttpClient()) {
      return client.send(builder.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(body)).build(),HttpResponse.BodyHandlers.ofString());
    }
  }

  @Test void imports50ProductsAnd53VariantsWithJsonMetadata() throws Exception {
    seed();assertEquals(50,products.count());assertEquals(53,variants.count());
    assertEquals(530,variants.findAll().stream().mapToInt(ProductVariant::getStockQuantity).sum());
    var cards=service.list(Filter.empty(),"latest");assertEquals(53,cards.size());
    assertEquals(11,cards.stream().filter(p->p.gender().equals("WOMEN")).count());
    assertEquals(4,cards.stream().filter(p->p.category().equals("DRESS")&&p.gender().equals("WOMEN")).count());
    assertTrue(cards.stream().allMatch(p->p.aiMetadata().containsKey("styleTags")));
    assertTrue(cards.stream().allMatch(p->p.options().size()==1));
    var response=http("GET","/products/candidates?category=TOP&color=WHITE&size=M",null);
    assertEquals(200,response.statusCode(),response.body());
    var target=java.nio.file.Path.of("build/catalog-response-examples/white_top_candidates.json");
    java.nio.file.Files.createDirectories(target.getParent());java.nio.file.Files.writeString(target,response.body());
  }
  @Test void sameColorSizesAreOneCardAndDifferentColorsAreSeparate(){
    var detail=service.createProduct(tee(List.of(option("TEE-W-M","WHITE","M",10),option("TEE-W-L","WHITE","L",5),option("TEE-B-M","BLACK","M",7)),19000));
    assertEquals(1,products.count());assertEquals(3,variants.count());assertEquals(2,detail.colors().size());
    var white=detail.colors().stream().filter(x->x.color().equals("WHITE")).findFirst().orElseThrow();
    assertEquals(List.of("M","L"),white.availableSizes());assertEquals(2,white.options().size());
    assertEquals("IMG-WHITE",white.imageKey());
  }
  @Test void clothingAndShoeSizesFilterSeparately() throws Exception {
    seed();assertEquals(8,service.list(filter(null,"SHOES","250","MM",null,null),"latest").size());
    assertTrue(service.list(filter(null,"SHOES","M",null,null,null),"latest").isEmpty());
    assertEquals(15,service.list(filter(null,"TOP","M","ALPHA",null,null),"latest").size());
  }
  @Test void genderIncludesUnisexButDoesNotLeakWomenProductsToMen() throws Exception {
    seed();var men=service.list(filter("MEN",null,null,null,null,null),"latest");
    assertEquals(42,men.size());assertTrue(men.stream().allMatch(p->p.gender().equals("UNISEX")));
    assertEquals(53,service.list(filter("WOMEN",null,null,null,null,null),"latest").size());
  }
  @Test void priceFilterUsesCommonProductPrice() throws Exception {
    seed();var result=service.list(filter(null,"TOP",null,null,19000,24000),"priceAsc");
    assertEquals(4,result.size());assertTrue(result.stream().allMatch(p->p.price()>=19000&&p.price()<=24000));
  }
  @Test void soldOutSizesDoNotBecomeAvailableOrEligibleCandidates(){
    service.createProduct(tee(List.of(option("TEE-W-M","WHITE","M",0),option("TEE-W-L","WHITE","L",3)),19000));
    assertEquals(List.of("L"),service.list(Filter.empty(),"latest").getFirst().availableSizes());
    assertTrue(service.list(filter(null,"TOP","M",null,null,null),"latest").isEmpty());
  }
  @Test void duplicateProductCodeAndCrossProductSkuAreRejectedWithoutOrphans(){
    var request=tee(List.of(option("TEE-W-M","WHITE","M",10)),19000);service.createProduct(request);
    assertEquals(409,assertThrows(ResponseStatusException.class,()->service.createProduct(request)).getStatusCode().value());
    var other=new ProductRequestDto("PRD-OTHER",request.productName(),request.category(),request.subCategory(),request.gender(),request.price(),request.currency(),request.pattern(),request.fit(),request.length(),request.sleeveLength(),request.neckline(),request.aiMetadata(),request.variants());
    assertEquals(409,assertThrows(ResponseStatusException.class,()->service.createProduct(other)).getStatusCode().value());
    assertEquals(1,products.count());assertEquals(1,variants.count());
  }
  @Test void duplicateColorSizeWithDifferentSkusIsRejected(){
    var request=tee(List.of(option("TEE-A","WHITE","M",10),option("TEE-B","WHITE","M",10)),19000);
    assertEquals(400,assertThrows(ResponseStatusException.class,()->service.createProduct(request)).getStatusCode().value());
    assertEquals(0,products.count());assertEquals(0,variants.count());
  }
  @Test void sameColorDifferentImageKeysAreRejected(){
    var good=option("TEE-W-M","WHITE","M",10);var b=option("TEE-W-L","WHITE","L",10);
    var bad=new VariantRequestDto(b.sku(),b.displayName(),b.color(),b.size(),b.sizeUnit(),b.stockQuantity(),"IMG-OTHER",b.imageUrl(),b.imageSha256(),b.visualMetadata());
    assertThrows(ResponseStatusException.class,()->service.createProduct(tee(List.of(good,bad),19000)));
    assertEquals(0,products.count());
  }
  @Test void sharedPriceUpdateChangesEveryColorWithoutDuplicatingIt(){
    var items=List.of(option("TEE-W-M","WHITE","M",10),option("TEE-B-M","BLACK","M",10));
    var d=service.createProduct(tee(items,19000));service.updateProduct(d.id(),tee(items,23000));
    assertTrue(service.getProduct(d.id()).colors().stream().allMatch(x->x.price()==23000));
    assertEquals(2,variants.count());
  }
  @Test void failedUpdateRollsBackRemovedOptionsAndCommonFields(){
    var items=List.of(option("TEE-W-M","WHITE","M",10),option("TEE-B-M","BLACK","M",10));
    var d=service.createProduct(tee(items,19000));
    var invalid=tee(List.of(option("TEE-W-M","WHITE","L",10)),25000);
    assertThrows(ResponseStatusException.class,()->service.updateProduct(d.id(),invalid));
    assertEquals(2,variants.count());assertEquals(19000,service.getProduct(d.id()).price());
    assertEquals("M",variants.findBySku("TEE-W-M").orElseThrow().getSize());
  }
  @Test void fullUpdateRemovesOmittedOptionsAndKeepsRemainingOptionId(){
    var white=option("TEE-W-M","WHITE","M",10);var black=option("TEE-B-M","BLACK","M",10);
    var d=service.createProduct(tee(List.of(white,black),19000));var id=variants.findBySku("TEE-W-M").orElseThrow().getId();
    service.updateProduct(d.id(),tee(List.of(white),19000));assertEquals(1,variants.count());
    assertEquals(id,variants.findBySku("TEE-W-M").orElseThrow().getId());
  }
  @Test void deletesOptionsBeforeProduct(){
    var d=service.createProduct(tee(List.of(option("TEE-W-M","WHITE","M",10)),19000));service.deleteProduct(d.id());
    assertEquals(0,products.count());assertEquals(0,variants.count());
  }
  @Test void keywordWildcardsAreTreatedAsLiteralCharacters(){
    service.createProduct(tee(List.of(option("TEE-W-M","WHITE","M",10)),19000));
    var f=new Filter(null,null,null,null,null,null,null,"%",null,null,null,true);
    assertTrue(service.list(f,"latest").isEmpty());
  }
  @Test void httpPostAndCandidatesReturnGroupedOptionsAndMetadata() throws Exception {
    var request=tee(List.of(option("TEE-W-M","WHITE","M",10),option("TEE-W-L","WHITE","L",10)),19000);
    var created=http("POST","/products",mapper.writeValueAsString(request));assertEquals(200,created.statusCode(),created.body());
    var response=http("GET","/products/candidates?category=TOP&size=M",null);assertEquals(200,response.statusCode());
    var body=mapper.readTree(response.body());assertEquals(1,body.size());assertEquals(1,body.get(0).get("options").size());
    assertEquals("PRD-TEST::WHITE",body.get(0).get("candidateKey").asText());assertTrue(body.get(0).get("aiMetadata").has("styleTags"));
    var all=mapper.readTree(http("GET","/products",null).body());assertEquals(1,all.size());assertEquals(2,all.get(0).get("availableSizes").size());
  }
  @Test void httpInvalidPriceAndInvalidPageAre400() throws Exception {
    var request=tee(List.of(option("TEE-W-M","WHITE","M",10)),0);
    assertEquals(400,http("POST","/products",mapper.writeValueAsString(request)).statusCode());
    assertEquals(0,products.count());assertEquals(400,http("GET","/products/filter?page=-1",null).statusCode());
  }
  @Test void paginationCountsColorCardsNotProductsOrSizes(){
    service.createProduct(tee(List.of(option("TEE-W-M","WHITE","M",10),option("TEE-W-L","WHITE","L",10),option("TEE-B-M","BLACK","M",10)),19000));
    var page=service.page(Filter.empty(),0,1,"latest");assertEquals(2,page.getTotalElements());assertEquals(1,page.getContent().size());
  }

  @Test void nullVariantElementMustReturn400WithoutPersistingAnything() throws Exception {
    var invalid=tee(java.util.Collections.singletonList(null),19000);
    var result=http("POST","/products",mapper.writeValueAsString(invalid));
    assertEquals(400,result.statusCode(),result.body());
    assertEquals(0,products.count());assertEquals(0,variants.count());
  }

  @Test void httpDuplicateAndMissingProductsReturnConflictAndNotFound() throws Exception {
    var request=tee(List.of(option("TEE-W-M","WHITE","M",10)),19000);
    assertEquals(200,http("POST","/products",mapper.writeValueAsString(request)).statusCode());
    assertEquals(409,http("POST","/products",mapper.writeValueAsString(request)).statusCode());
    assertEquals(404,http("GET","/products/9223372036854775807",null).statusCode());
    assertEquals(404,http("DELETE","/products/9223372036854775807",null).statusCode());
    assertEquals(1,products.count());assertEquals(1,variants.count());
  }

  @Test void httpDetailIncludesSoldOutOptionsAndFilterCanIncludeThem() throws Exception {
    var detail=service.createProduct(tee(List.of(option("TEE-W-M","WHITE","M",0),option("TEE-W-L","WHITE","L",3)),19000));
    var body=mapper.readTree(http("GET","/products/"+detail.id(),null).body());
    assertEquals(1,body.get("colors").size());
    assertEquals(2,body.get("colors").get(0).get("options").size());
    assertEquals("L",body.get("colors").get(0).get("availableSizes").get(0).asText());
    var filtered=mapper.readTree(http("GET","/products/filter?size=M&sizeUnit=ALPHA",null).body());
    assertEquals(0,filtered.get("totalElements").asInt());
    var includingSoldOut=mapper.readTree(http("GET","/products/filter?size=M&sizeUnit=ALPHA&inStockOnly=false",null).body());
    assertEquals(1,includingSoldOut.get("totalElements").asInt());
    assertEquals(0,includingSoldOut.get("content").get(0).get("options").get(0).get("stockQuantity").asInt());
  }

  @Test void httpUpdateReplacesOptionsAndDeleteRemovesThem() throws Exception {
    var white=option("TEE-W-M","WHITE","M",10);var black=option("TEE-B-M","BLACK","M",7);
    var detail=service.createProduct(tee(List.of(white,black),19000));
    var variantId=variants.findBySku(white.sku()).orElseThrow().getId();
    var response=http("PUT","/products/"+detail.id(),mapper.writeValueAsString(tee(List.of(white),23000)));
    assertEquals(200,response.statusCode(),response.body());
    var body=mapper.readTree(response.body());
    assertEquals(23000,body.get("price").asInt());assertEquals(1,body.get("colors").size());
    assertEquals(variantId.longValue(),body.get("colors").get(0).get("options").get(0).get("variantId").asLong());
    assertEquals(1,variants.count());
    assertEquals(200,http("DELETE","/products/"+detail.id(),null).statusCode());
    assertEquals(0,products.count());assertEquals(0,variants.count());
  }

  @Test void memberCanSignUpAndStayLoggedInAfterProductChanges() throws Exception {
    String name="catalog"+UUID.randomUUID().toString().substring(0,8);
    String email=name+"@example.com";
    var signup=HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/member/signup"))
        .header("Content-Type","application/x-www-form-urlencoded")
        .POST(HttpRequest.BodyPublishers.ofString("name="+name+"&email="+email+"&password=password123&password2=password123")).build();
    try(var client=HttpClient.newBuilder().cookieHandler(new CookieManager()).build()){
      var signedUp=client.send(signup,HttpResponse.BodyHandlers.ofString());
      assertEquals(200,signedUp.statusCode());assertEquals("회원가입이 완료되었습니다.",signedUp.body());
      var login=HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/login"))
          .header("Content-Type","application/x-www-form-urlencoded")
          .POST(HttpRequest.BodyPublishers.ofString("username="+name+"&password=password123")).build();
      assertEquals(202,client.send(login,HttpResponse.BodyHandlers.ofString()).statusCode());
      var detail=service.createProduct(tee(List.of(option("TEE-W-M","WHITE","M",10)),19000));
      service.deleteProduct(detail.id());
      var me=client.send(HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/member/me")).GET().build(),HttpResponse.BodyHandlers.ofString());
      assertEquals(200,me.statusCode(),me.body());
      var member=mapper.readTree(me.body());
      assertEquals(name,member.get("name").asText());assertEquals(email,member.get("email").asText());
    }
  }

  @Test void all53StaticImagesMatchTheSourceHashesOverHttp() throws Exception {
    var bundle=mapper.readTree(java.nio.file.Files.readString(java.nio.file.Path.of("catalog/catalog_bundle.json")));
    assertEquals(53,bundle.get("assets").size());
    try(var client=HttpClient.newHttpClient()){
      for(var asset:bundle.get("assets")){
        String filename=java.nio.file.Path.of(asset.get("imageFile").asText()).getFileName().toString();
        var request=HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/catalog53/"+filename)).GET().build();
        var response=client.send(request,HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200,response.statusCode(),filename);
        assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("image/png"),filename);
        String hash=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(response.body()));
        assertEquals(asset.get("sha256").asText(),hash,filename);
      }
    }
  }
}
