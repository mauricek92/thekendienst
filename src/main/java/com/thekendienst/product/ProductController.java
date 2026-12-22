package com.thekendienst.product;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class ProductController {

    public record ProductResponse(Long id, String name, BigDecimal price, boolean active) {
    }

    public record CreateProductRequest(String name, BigDecimal price) {
    }

    public record UpdateProductRequest(String name, BigDecimal price, Boolean active) {
    }

    private final ProductRepository productRepository;

    public ProductController(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /** Sell page uses active=true; admin page lists all. */
    @GetMapping("/products")
    public List<ProductResponse> products(@RequestParam(required = false) Boolean active) {
        List<Product> products = (active != null && active)
                ? productRepository.findByActiveTrueOrderByNameAsc()
                : productRepository.findAll(org.springframework.data.domain.Sort.by("name"));
        return products.stream().map(this::toResponse).toList();
    }

    @PostMapping("/admin/products")
    public ProductResponse createProduct(@RequestBody CreateProductRequest request) {
        if (request.name() == null || request.name().isBlank() || request.price() == null
                || request.price().signum() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "name and a valid price are required");
        }
        if (productRepository.existsByName(request.name())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "product name already taken");
        }
        return toResponse(productRepository.save(new Product(request.name(), request.price())));
    }

    @PutMapping("/admin/products/{id}")
    public ProductResponse updateProduct(@PathVariable Long id, @RequestBody UpdateProductRequest request) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "product not found"));
        if (request.name() != null && !request.name().isBlank()) {
            product.setName(request.name());
        }
        if (request.price() != null) {
            if (request.price().signum() < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid price");
            }
            product.setPrice(request.price());
        }
        if (request.active() != null) {
            product.setActive(request.active());
        }
        return toResponse(productRepository.save(product));
    }

    private ProductResponse toResponse(Product product) {
        return new ProductResponse(product.getId(), product.getName(), product.getPrice(), product.isActive());
    }
}
