package com.example.aishopping.product;

import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice(assignableTypes=ProductController.class)
public class ProductApiExceptionHandler {
  @ExceptionHandler(DataIntegrityViolationException.class)
  ResponseEntity<Map<String,String>> duplicate(DataIntegrityViolationException e){
    return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message","상품 코드·SKU·옵션 중복 또는 DB 제약조건을 확인해주세요."));
  }
}
