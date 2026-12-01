package com.stockflow.catalog.product;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.stockflow.catalog.category.Category;
import com.stockflow.catalog.category.CategoryRepository;
import com.stockflow.shared.error.ConflictException;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProductServiceTest {

    private ProductRepository productRepository;
    private CategoryRepository categoryRepository;
    private ProductService productService;

    @BeforeEach
    void setUp() {
        productRepository = mock(ProductRepository.class);
        categoryRepository = mock(CategoryRepository.class);
        productService = new ProductService(productRepository, categoryRepository);
    }

    @Test
    void normalizesSkuAndNameBeforeSaving() {
        UUID categoryId = UUID.randomUUID();
        Category category = new Category("Ferramentas");
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        when(productRepository.existsBySku("CHAVE-01")).thenReturn(false);
        when(productRepository.save(any(Product.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ProductResponse response = productService.create(new CreateProductRequest(
                " chave-01 ",
                " Chave inglesa ",
                " Aço ",
                new BigDecimal("29.90"),
                categoryId));

        assertEquals("CHAVE-01", response.sku());
        assertEquals("Chave inglesa", response.name());
        assertEquals("Aço", response.description());
        assertEquals(new BigDecimal("29.90"), response.unitPrice());
        assertEquals("Ferramentas", response.categoryName());
    }

    @Test
    void rejectsDuplicateSkuAfterNormalization() {
        UUID categoryId = UUID.randomUUID();
        when(productRepository.existsBySku("CHAVE-01")).thenReturn(true);

        assertThrows(ConflictException.class, () -> productService.create(
                new CreateProductRequest(
                        "chave-01",
                        "Chave inglesa",
                        null,
                        new BigDecimal("29.90"),
                        categoryId)));
    }

    @Test
    void rejectsInactiveCategory() {
        UUID categoryId = UUID.randomUUID();
        Category category = new Category("Ferramentas");
        category.deactivate();
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        when(productRepository.existsBySku("CHAVE-01")).thenReturn(false);

        assertThrows(ConflictException.class, () -> productService.create(
                new CreateProductRequest(
                        "CHAVE-01",
                        "Chave inglesa",
                        null,
                        new BigDecimal("29.90"),
                        categoryId)));
    }
}
