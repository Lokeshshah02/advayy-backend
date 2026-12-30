package com.advayy.backend.controller;

import com.advayy.backend.dto.request.BatchProductRequest;
import com.advayy.backend.dto.request.ProductRequest;
import com.advayy.backend.dto.response.ApiResponse;
import com.advayy.backend.dto.response.ProductSearchResponse;
import com.advayy.backend.model.Category;
import com.advayy.backend.model.Product;
import com.advayy.backend.model.User;
import com.advayy.backend.service.AuthService;
import com.advayy.backend.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ProductController {

    @Autowired
    private ProductService productService;

    @Autowired
    private AuthService authService;

    @GetMapping("/products/search")
    public ResponseEntity<?> searchProducts(
            @RequestParam String q,
            @RequestParam Double latitude,
            @RequestParam Double longitude,
            @RequestParam(defaultValue = "5.0") Double radius) {
        try {
            List<ProductSearchResponse> results = productService.searchProductsNearby(q, latitude, longitude, radius);
            return ResponseEntity.ok(new ApiResponse(true, "Search results loaded successfully!", results));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @GetMapping("/stores/{storeId}/products")
    public ResponseEntity<?> getProductsByStore(
            @PathVariable String storeId,
            @RequestParam(required = false) String categoryId) {
        try {
            List<Product> products;
            if (categoryId != null && !categoryId.trim().isEmpty()) {
                products = productService.getProductsByStoreIdAndCategoryId(storeId, categoryId);
            } else {
                products = productService.getProductsByStoreId(storeId);
            }
            return ResponseEntity.ok(new ApiResponse(true, "Store products loaded successfully!", products));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PostMapping("/products")
    @PreAuthorize("hasRole('STORE_MANAGER')")
    public ResponseEntity<?> createProduct(@Valid @RequestBody ProductRequest productRequest) {
        try {
            User currentManager = authService.getCurrentUser();
            Product product = productService.createProduct(productRequest, currentManager.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Product added successfully!", product));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PostMapping("/products/batch")
    @PreAuthorize("hasRole('STORE_MANAGER')")
    public ResponseEntity<?> createBatchProducts(@Valid @RequestBody BatchProductRequest batchRequest) {
        try {
            User currentManager = authService.getCurrentUser();
            List<Product> products = productService.createBatchProducts(batchRequest, currentManager.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Starter catalog products added!", products));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PutMapping("/products/{id}")
    @PreAuthorize("hasRole('STORE_MANAGER')")
    public ResponseEntity<?> updateProduct(
            @PathVariable String id,
            @Valid @RequestBody ProductRequest productRequest) {
        try {
            User currentManager = authService.getCurrentUser();
            Product product = productService.updateProduct(id, productRequest, currentManager.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Product updated successfully!", product));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @DeleteMapping("/products/{id}")
    @PreAuthorize("hasRole('STORE_MANAGER')")
    public ResponseEntity<?> deleteProduct(@PathVariable String id) {
        try {
            User currentManager = authService.getCurrentUser();
            productService.deleteProduct(id, currentManager.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Product deleted successfully!"));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PatchMapping("/products/{id}/availability")
    @PreAuthorize("hasRole('STORE_MANAGER')")
    public ResponseEntity<?> toggleProductAvailability(@PathVariable String id) {
        try {
            User currentManager = authService.getCurrentUser();
            Product product = productService.toggleProductAvailability(id, currentManager.getId());
            return ResponseEntity.ok(new ApiResponse(true, "Product availability toggled successfully!", product));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    // Category Endpoints
    @GetMapping("/categories")
    public ResponseEntity<?> getAllCategories() {
        try {
            List<Category> categories = productService.getAllCategories();
            return ResponseEntity.ok(new ApiResponse(true, "Categories loaded successfully!", categories));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }

    @PostMapping("/categories")
    @PreAuthorize("hasRole('STORE_MANAGER')")
    public ResponseEntity<?> createCategory(@Valid @RequestBody Category category) {
        try {
            Category created = productService.createCategory(category);
            return ResponseEntity.ok(new ApiResponse(true, "Category created successfully!", created));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(new ApiResponse(false, ex.getMessage()));
        }
    }
}
