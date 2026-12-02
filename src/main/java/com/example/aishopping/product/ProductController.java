package com.example.aishopping.product;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;
import static com.example.aishopping.product.CatalogDtos.*;

@RestController @RequestMapping("/products") @RequiredArgsConstructor
public class ProductController {
  private final ProductService service;
  @GetMapping public List<ProductResponseDto> all(){return service.list(Filter.empty(),"latest");}
  @GetMapping("/{id}") public Detail detail(@PathVariable Long id){return service.getProduct(id);}
  @PostMapping public Detail create(@Valid @RequestBody ProductRequestDto request){return service.createProduct(request);}
  @PutMapping("/{id}") public Detail update(@PathVariable Long id,@Valid @RequestBody ProductRequestDto request){return service.updateProduct(id,request);}
  @DeleteMapping("/{id}") public void delete(@PathVariable Long id){service.deleteProduct(id);}

  @GetMapping("/filter") public Page<ProductResponseDto> filter(
      @RequestParam(required=false) String gender,@RequestParam(required=false) String category,
      @RequestParam(required=false) String color,@RequestParam(required=false) String size,
      @RequestParam(required=false) String sizeUnit,@RequestParam(required=false) Integer minPrice,
      @RequestParam(required=false) Integer maxPrice,@RequestParam(required=false) String keyword,
      @RequestParam(required=false) String subCategory,@RequestParam(required=false) String fit,
      @RequestParam(required=false) String pattern,@RequestParam(defaultValue="true") boolean inStockOnly,
      @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="10") int pageSize,
      @RequestParam(defaultValue="latest") String sort){
    return service.page(new Filter(gender,category,color,size,sizeUnit,minPrice,maxPrice,keyword,subCategory,fit,pattern,inStockOnly),page,pageSize,sort);
  }

  /** Same grouped contract for the AI caller; no metadata is discarded here. */
  @GetMapping("/candidates") public List<ProductResponseDto> candidates(
      @RequestParam String category,@RequestParam(required=false) String gender,
      @RequestParam(required=false) String size,@RequestParam(required=false) String sizeUnit,
      @RequestParam(required=false) String color,@RequestParam(required=false) Integer maxPrice,
      @RequestParam(required=false) String subCategory,@RequestParam(required=false) String fit,
      @RequestParam(required=false) String pattern){
    return service.list(new Filter(gender,category,color,size,sizeUnit,null,maxPrice,null,subCategory,fit,pattern,true),"priceAsc");
  }

  @GetMapping("/search") public List<ProductResponseDto> search(@RequestParam String keyword){return query(null,null,null,null,keyword);}
  @GetMapping("/category") public List<ProductResponseDto> category(@RequestParam String category){return query(null,category,null,null,null);}
  @GetMapping("/gender") public List<ProductResponseDto> gender(@RequestParam String gender){return query(gender,null,null,null,null);}
  @GetMapping("/color") public List<ProductResponseDto> color(@RequestParam String color){return query(null,null,color,null,null);}
  @GetMapping("/size") public List<ProductResponseDto> size(@RequestParam String size){return query(null,null,null,size,null);}
  @GetMapping("/sort") public List<ProductResponseDto> sort(@RequestParam String sort){return service.list(Filter.empty(),sort);}
  @GetMapping("/page") public Page<ProductResponseDto> page(@RequestParam(defaultValue="0") int page,
      @RequestParam(defaultValue="10") int size,@RequestParam(defaultValue="latest") String sort){return service.page(Filter.empty(),page,size,sort);}
  private List<ProductResponseDto> query(String gender,String category,String color,String size,String keyword){
    return service.list(new Filter(gender,category,color,size,null,null,null,keyword,null,null,null,true),"latest");
  }
}
