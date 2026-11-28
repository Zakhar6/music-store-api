package com.musicstore.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:5432/music_store_test",
        "spring.flyway.baseline-on-migrate=false",
        "ADMIN_PASSWORD=TestAdmin123",
        "USER_PASSWORD=TestUser123"
})
@AutoConfigureMockMvc
@Transactional
class ProductApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CacheManager cacheManager;

    @BeforeEach
    @AfterEach
    void clearCaches() {
        cacheManager.getCacheNames().forEach(name ->
                cacheManager.getCache(name).clear());
    }

    @Test
    void shouldGetProductsWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void shouldRejectUnauthenticatedProductCreation() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Test Guitar", 100, "JUnit")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectProductCreationByUser() throws Exception {
        mockMvc.perform(post("/api/products")
                        .with(httpBasic("user", "TestUser123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Test Guitar", 100, "JUnit")))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldPerformProductCrudAsAdmin() throws Exception {
        long id = createProduct("Test Guitar", 100, "JUnit");

        mockMvc.perform(get("/api/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Test Guitar"));

        mockMvc.perform(put("/api/products/{id}", id)
                        .with(httpBasic("admin", "TestAdmin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Updated Guitar", 200, "JUnit")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(200));

        mockMvc.perform(get("/api/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Guitar"));

        mockMvc.perform(delete("/api/products/{id}", id)
                        .with(httpBasic("admin", "TestAdmin123")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/products/{id}", id))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldValidateInvalidProduct() throws Exception {
        mockMvc.perform(post("/api/products")
                        .with(httpBasic("admin", "TestAdmin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "",
                                    "price": -100,
                                    "stockQuantity": -5
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.price").exists())
                .andExpect(jsonPath("$.errors.stockQuantity").exists());
    }

    @Test
    void shouldReturnNotFoundForMissingProduct() throws Exception {
        mockMvc.perform(get("/api/products/{id}", Long.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Product not found"));
    }

    @Test
    void shouldFilterSortAndPaginateProducts() throws Exception {
        createProduct("Cheap Guitar", 100, "JUnit");
        createProduct("Expensive Guitar", 500, "JUnit");
        createProduct("Other Guitar", 900, "OtherBrand");

        mockMvc.perform(get("/api/products/search")
                        .param("category", "JUnit Guitars")
                        .param("brand", "JUnit")
                        .param("page", "0")
                        .param("size", "1")
                        .param("sortBy", "price")
                        .param("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name")
                        .value("Expensive Guitar"))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2));
    }

    @Test
    void shouldRejectInvalidPagination() throws Exception {
        mockMvc.perform(get("/api/products/search")
                        .param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail")
                        .value("Invalid page or size"));
    }

    @Test
    void shouldCacheProductAndEvictAfterUpdate() throws Exception {
        long id = createProduct("Cached Guitar", 100, "JUnit");

        mockMvc.perform(get("/api/products/{id}", id))
                .andExpect(status().isOk());

        assertNotNull(cacheManager.getCache("productById").get(id));

        mockMvc.perform(put("/api/products/{id}", id)
                        .with(httpBasic("admin", "TestAdmin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Cached Guitar", 250, "JUnit")))
                .andExpect(status().isOk());

        assertNull(cacheManager.getCache("productById").get(id));

        mockMvc.perform(get("/api/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(250));
    }

    private long createProduct(String name, int price, String brand)
            throws Exception {

        String response = mockMvc.perform(post("/api/products")
                        .with(httpBasic("admin", "TestAdmin123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson(name, price, brand)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        Number id = JsonPath.read(response, "$.id");
        return id.longValue();
    }

    private String productJson(String name, int price, String brand) {
        return """
                {
                    "name": "%s",
                    "description": "Integration test product",
                    "price": %d,
                    "category": "JUnit Guitars",
                    "brand": "%s",
                    "stockQuantity": 10
                }
                """.formatted(name, price, brand);
    }
}