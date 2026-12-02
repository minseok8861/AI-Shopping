package com.example.aishopping.product;

import static com.example.aishopping.product.CatalogDtos.*;

import jakarta.persistence.criteria.Predicate;
import jakarta.validation.Validator;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service @RequiredArgsConstructor
public class ProductService {
  private final ProductRepository products;
  private final ProductVariantRepository variants;
  private final Validator beanValidator;
  private static final List<String> ALPHA_SIZES=List.of("XS","S","M","L","XL","XXL","FREE");

  @Transactional public Detail createProduct(ProductRequestDto r){
    validateRequest(r);
    if(products.findByProductCode(r.productCode()).isPresent()) conflict("이미 등록된 상품 코드입니다.");
    validateSkuOwners(r,null);
    Product p=new Product();copyProduct(p,r);products.saveAndFlush(p);
    for(VariantRequestDto item:r.variants()){ProductVariant v=new ProductVariant();v.setProduct(p);copyVariant(v,item);variants.save(v);}
    variants.flush();return detail(p);
  }

  /** Full replacement of this product's options; omitted options are removed atomically. */
  @Transactional public Detail updateProduct(Long id,ProductRequestDto r){
    validateRequest(r);Product p=findProduct(id);
    if(!p.getProductCode().equals(r.productCode())) bad("상품 코드는 변경할 수 없습니다.");
    validateSkuOwners(r,id);
    Map<String,ProductVariant> existing=new HashMap<>();
    variants.findByProduct_IdOrderByIdAsc(id).forEach(v->existing.put(v.getSku(),v));
    Set<String> requested=new HashSet<>();r.variants().forEach(v->requested.add(v.sku()));
    for(ProductVariant v:existing.values())if(!requested.contains(v.getSku()))variants.delete(v);
    variants.flush();
    copyProduct(p,r);
    for(VariantRequestDto item:r.variants()){
      ProductVariant v=existing.get(item.sku());
      if(v==null){v=new ProductVariant();v.setProduct(p);}
      else if(!v.getColor().equals(item.color())||!v.getSize().equals(item.size())||!v.getSizeUnit().equals(item.sizeUnit()))
        bad("기존 SKU의 색상·사이즈를 바꿀 수 없습니다. 새 SKU를 사용해주세요.");
      copyVariant(v,item);variants.save(v);
    }
    products.flush();variants.flush();return detail(p);
  }

  @Transactional public void deleteProduct(Long id){
    Product p=findProduct(id);variants.deleteAll(variants.findByProduct_IdOrderByIdAsc(id));
    variants.flush();products.delete(p);
  }

  @Transactional(readOnly=true) public Detail getProduct(Long id){return detail(findProduct(id));}

  @Transactional(readOnly=true) public List<ProductResponseDto> list(Filter f,String sort){
    validateFilter(f);
    List<ProductResponseDto> cards=group(variants.findAll(specification(f)));
    Comparator<ProductResponseDto> order=switch(sort){
      case "priceAsc"->Comparator.comparing(ProductResponseDto::price);
      case "priceDesc"->Comparator.comparing(ProductResponseDto::price).reversed();
      case "latest"->Comparator.comparing(ProductResponseDto::id).reversed();
      default->throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"잘못된 정렬입니다.");
    };
    return cards.stream().sorted(order.thenComparing(ProductResponseDto::candidateKey)).toList();
  }

  @Transactional(readOnly=true) public Page<ProductResponseDto> page(Filter f,int page,int pageSize,String sort){
    if(page<0||pageSize<1||pageSize>100)bad("페이지는 0 이상, pageSize는 1~100이어야 합니다.");
    List<ProductResponseDto> all=list(f,sort);long start=(long)page*pageSize;
    List<ProductResponseDto> content=start>=all.size()?List.of():all.subList((int)start,(int)Math.min(start+pageSize,all.size()));
    return new PageImpl<>(content,PageRequest.of(page,pageSize),all.size());
  }

  private Detail detail(Product p){
    return new Detail(p.getId(),p.getProductCode(),p.getProductName(),p.getCategory(),p.getSubCategory(),
        p.getGender(),p.getPrice(),p.getCurrency(),p.getPattern(),p.getFit(),p.getLength(),
        p.getSleeveLength(),p.getNeckline(),p.getAiMetadata(),group(variants.findByProduct_IdOrderByIdAsc(p.getId())));
  }

  private List<ProductResponseDto> group(List<ProductVariant> source){
    Map<String,List<ProductVariant>> groups=new LinkedHashMap<>();
    source.stream().sorted(Comparator.comparing(ProductVariant::getSku)).forEach(v->groups.computeIfAbsent(
        v.getProduct().getProductCode()+"::"+v.getColor(),ignored->new ArrayList<>()).add(v));
    List<ProductResponseDto> result=new ArrayList<>();
    for(var entry:groups.entrySet()){
      List<ProductVariant> members=entry.getValue();ProductVariant v=members.getFirst();Product p=v.getProduct();
      List<Option> options=members.stream().sorted(Comparator.comparingInt(this::sizeOrder).thenComparing(ProductVariant::getSku))
          .map(x->new Option(x.getId(),x.getSku(),x.getSize(),x.getSizeUnit(),x.getStockQuantity())).toList();
      List<String> available=options.stream().filter(x->x.stockQuantity()>0).map(Option::size).distinct().toList();
      result.add(new ProductResponseDto(p.getId(),p.getProductCode(),entry.getKey(),v.getDisplayName(),
          p.getCategory(),p.getSubCategory(),p.getGender(),v.getColor(),p.getPrice(),p.getCurrency(),
          p.getPattern(),p.getFit(),p.getLength(),p.getSleeveLength(),p.getNeckline(),v.getImageKey(),v.getImageUrl(),
          available,options,p.getAiMetadata(),v.getVisualMetadata()));
    }
    return result;
  }

  private int sizeOrder(ProductVariant v){return "MM".equals(v.getSizeUnit())?Integer.parseInt(v.getSize()):ALPHA_SIZES.indexOf(v.getSize());}

  private Specification<ProductVariant> specification(Filter f){
    return (root,query,cb)->{
      var p=root.join("product");List<Predicate> conditions=new ArrayList<>();
      if(f.inStockOnly())conditions.add(cb.greaterThan(root.get("stockQuantity"),0));
      if(present(f.category()))conditions.add(cb.equal(p.get("category"),upper(f.category())));
      if(present(f.gender()))conditions.add(p.get("gender").in(upper(f.gender()),"UNISEX"));
      if(present(f.color()))conditions.add(cb.equal(root.get("color"),upper(f.color())));
      if(present(f.size()))conditions.add(cb.equal(root.get("size"),upper(f.size())));
      if(present(f.sizeUnit()))conditions.add(cb.equal(root.get("sizeUnit"),upper(f.sizeUnit())));
      if(present(f.subCategory()))conditions.add(cb.equal(p.get("subCategory"),upper(f.subCategory())));
      if(present(f.fit()))conditions.add(cb.equal(p.get("fit"),upper(f.fit())));
      if(present(f.pattern()))conditions.add(cb.equal(p.get("pattern"),upper(f.pattern())));
      if(f.minPrice()!=null)conditions.add(cb.ge(p.get("price"),f.minPrice()));
      if(f.maxPrice()!=null)conditions.add(cb.le(p.get("price"),f.maxPrice()));
      if(present(f.keyword())){
        String term="%"+f.keyword().strip().toLowerCase(Locale.ROOT).replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%";
        conditions.add(cb.or(cb.like(cb.lower(p.get("productName")),term,'\\'),cb.like(cb.lower(root.get("displayName")),term,'\\')));
      }
      return cb.and(conditions.toArray(Predicate[]::new));
    };
  }

  private void validateRequest(ProductRequestDto r){
    if(r==null||!beanValidator.validate(r).isEmpty())bad("상품 또는 옵션 입력값이 유효하지 않습니다.");
    Set<String> skus=new HashSet<>(),combinations=new HashSet<>();Map<String,VariantRequestDto> colors=new HashMap<>();
    for(VariantRequestDto v:r.variants()){
      if(!skus.add(v.sku()))bad("같은 SKU가 중복됐습니다.");
      if(!combinations.add(v.color()+"::"+v.sizeUnit()+"::"+v.size()))bad("같은 색상·사이즈 옵션이 중복됐습니다.");
      if("SHOES".equals(r.category())){
        if(!"MM".equals(v.sizeUnit())||!v.size().matches("[1-9][0-9]{2}"))bad("신발 사이즈는 mm 단위 문자열이어야 합니다.");
      }else if(!"ALPHA".equals(v.sizeUnit())||!ALPHA_SIZES.contains(v.size()))bad("의류 사이즈 단위를 확인해주세요.");
      VariantRequestDto prior=colors.putIfAbsent(v.color(),v);
      if(prior!=null&&(!prior.displayName().equals(v.displayName())||!prior.imageKey().equals(v.imageKey())
          ||!Objects.equals(prior.imageUrl(),v.imageUrl())||!prior.imageSha256().equals(v.imageSha256())
          ||!prior.visualMetadata().equals(v.visualMetadata())))bad("같은 색상의 사이즈 옵션은 표시명·이미지·관찰 정보를 공유해야 합니다.");
    }
  }

  private void validateSkuOwners(ProductRequestDto r,Long productId){
    for(VariantRequestDto v:r.variants())variants.findBySku(v.sku()).ifPresent(existing->{
      if(productId==null||!existing.getProduct().getId().equals(productId))conflict("다른 상품에 등록된 SKU입니다: "+v.sku());
    });
  }

  private void validateFilter(Filter f){
    if(f.minPrice()!=null&&f.minPrice()<0||f.maxPrice()!=null&&f.maxPrice()<0
        ||f.minPrice()!=null&&f.maxPrice()!=null&&f.minPrice()>f.maxPrice())bad("가격 범위가 유효하지 않습니다.");
    if(present(f.gender())&&!Set.of("MEN","WOMEN","UNISEX").contains(upper(f.gender())))bad("성별 코드가 유효하지 않습니다.");
    if(present(f.sizeUnit())&&!Set.of("ALPHA","MM").contains(upper(f.sizeUnit())))bad("사이즈 단위가 유효하지 않습니다.");
  }

  private Product findProduct(Long id){return products.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"상품이 없습니다."));}
  private static boolean present(String s){return s!=null&&!s.isBlank();}
  private static String upper(String s){return s.strip().toUpperCase(Locale.ROOT);}
  private static void bad(String s){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,s);}
  private static void conflict(String s){throw new ResponseStatusException(HttpStatus.CONFLICT,s);}
  private static void copyProduct(Product p,ProductRequestDto r){
    p.setProductCode(r.productCode());p.setProductName(r.productName());p.setCategory(r.category());p.setSubCategory(r.subCategory());
    p.setGender(r.gender());p.setPrice(r.price());p.setCurrency(r.currency());p.setPattern(r.pattern());p.setFit(r.fit());
    p.setLength(r.length());p.setSleeveLength(r.sleeveLength());p.setNeckline(r.neckline());p.setAiMetadata(new LinkedHashMap<>(r.aiMetadata()));
  }
  private static void copyVariant(ProductVariant v,VariantRequestDto r){
    v.setSku(r.sku());v.setDisplayName(r.displayName());v.setColor(r.color());v.setSize(r.size());v.setSizeUnit(r.sizeUnit());
    v.setStockQuantity(r.stockQuantity());v.setImageKey(r.imageKey());v.setImageUrl(r.imageUrl());v.setImageSha256(r.imageSha256());
    v.setVisualMetadata(new LinkedHashMap<>(r.visualMetadata()));
  }
}
