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
import java.util.List;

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

    public List<ProductDTO> getAllProducts() {
        return productRepository.findAll()
                .stream()
                .map(this::toDTO)
                .toList();
    }

    public ProductDTO getProductById(Long id) {
        return toDTO(findProduct(id));
    }

    public ProductDTO createProduct(ProductDTO dto) {
        Product product = new Product();
        updateFields(product, dto);
        return toDTO(productRepository.save(product));
    }

    public ProductDTO updateProduct(Long id, ProductDTO dto) {
        Product product = findProduct(id);
        updateFields(product, dto);
        return toDTO(productRepository.save(product));
    }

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