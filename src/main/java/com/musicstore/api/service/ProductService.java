package com.musicstore.api.service;

import com.musicstore.api.dto.ProductDTO;
import com.musicstore.api.model.Product;
import com.musicstore.api.model.Category;
import com.musicstore.api.model.Brand;
import com.musicstore.api.repository.ProductRepository;
import com.musicstore.api.repository.CategoryRepository;
import com.musicstore.api.repository.BrandRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.CacheEvict;

import java.util.List;
import java.util.Locale;

@Service
@Transactional
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;

    public ProductService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            BrandRepository brandRepository) {

        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
    }

    public Page<ProductDTO> searchProducts(
            String category,
            String brand,
            int page,
            int size,
            String sortBy,
            String direction) {

        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid page or size");
        }

        if (!List.of("id", "name", "price", "stockQuantity")
                .contains(sortBy)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid sort field");
        }

        if (!"asc".equalsIgnoreCase(direction)
                && !"desc".equalsIgnoreCase(direction)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid sort direction");
        }

        Sort sort = Sort.by(
                Sort.Direction.fromString(direction), sortBy);

        if (!"id".equals(sortBy)) {
            sort = sort.and(Sort.by("id"));
        }

        Pageable pageable = PageRequest.of(page, size, sort);

        Specification<Product> specification =
                (root, query, cb) -> cb.conjunction();

        if (category != null && !category.isBlank()) {
            specification = specification.and(
                    (root, query, cb) -> cb.equal(
                            cb.lower(root.get("category").get("name")),
                            category.trim().toLowerCase(Locale.ROOT)));
        }

        if (brand != null && !brand.isBlank()) {
            specification = specification.and(
                    (root, query, cb) -> cb.equal(
                            cb.lower(root.get("brand").get("name")),
                            brand.trim().toLowerCase(Locale.ROOT)));
        }

        return productRepository.findAll(specification, pageable)
                .map(this::toDTO);
    }

    @Cacheable("products")
    public List<ProductDTO> getAllProducts() {
        return productRepository.findAll()
                .stream()
                .map(this::toDTO)
                .toList();
    }

    @Cacheable("productById")
    public ProductDTO getProductById(Long id) {
        return toDTO(findProduct(id));
    }

    @CacheEvict(value = {"products", "productById"}, allEntries = true)
    public ProductDTO createProduct(ProductDTO dto) {
        Product product = new Product();
        updateFields(product, dto);
        return toDTO(productRepository.save(product));
    }

    @CacheEvict(value = {"products", "productById"}, allEntries = true)
    public ProductDTO updateProduct(Long id, ProductDTO dto) {
        Product product = findProduct(id);
        updateFields(product, dto);
        return toDTO(productRepository.save(product));
    }

    @CacheEvict(value = {"products", "productById"}, allEntries = true)
    public void deleteProduct(Long id) {
        productRepository.delete(findProduct(id));
    }

    private Product findProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Product not found"));
    }

    private void updateFields(Product product, ProductDTO dto) {
        product.setName(dto.getName());
        product.setDescription(dto.getDescription());
        product.setPrice(dto.getPrice());
        product.setStockQuantity(dto.getStockQuantity());

        product.setCategory(findOrCreateCategory(dto.getCategory()));
        product.setBrand(findOrCreateBrand(dto.getBrand()));
    }

    private Category findOrCreateCategory(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }

        String normalizedName = name.trim();

        return categoryRepository.findByName(normalizedName)
                .orElseGet(() -> {
                    Category category = new Category();
                    category.setName(normalizedName);
                    return categoryRepository.save(category);
                });
    }

    private Brand findOrCreateBrand(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }

        String normalizedName = name.trim();

        return brandRepository.findByName(normalizedName)
                .orElseGet(() -> {
                    Brand brand = new Brand();
                    brand.setName(normalizedName);
                    return brandRepository.save(brand);
                });
    }

    private ProductDTO toDTO(Product product) {
        ProductDTO dto = new ProductDTO();

        dto.setId(product.getId());
        dto.setName(product.getName());
        dto.setDescription(product.getDescription());
        dto.setPrice(product.getPrice());
        dto.setStockQuantity(product.getStockQuantity());

        dto.setCategory(product.getCategory() != null
                ? product.getCategory().getName() : null);

        dto.setBrand(product.getBrand() != null
                ? product.getBrand().getName() : null);

        return dto;
    }
}