package com.stockflow.inventory;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stockflow.catalog.category.Category;
import com.stockflow.catalog.category.CategoryRepository;
import com.stockflow.catalog.product.Product;
import com.stockflow.catalog.product.ProductRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class InventoryReportIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private InventoryBalanceRepository balanceRepository;

    @Autowired
    private StockMovementRepository movementRepository;

    private final List<UUID> productIds = new ArrayList<>();
    private UUID categoryId;

    @BeforeEach
    void createCategory() {
        Category category = categoryRepository.save(new Category("Relatório " + UUID.randomUUID()));
        categoryId = category.getId();
    }

    @AfterEach
    void removeFixtures() {
        for (UUID productId : productIds) {
            movementRepository.deleteAll(
                    movementRepository.findAllByProductIdOrderByOccurredAtDesc(productId));
            balanceRepository.deleteById(productId);
            productRepository.deleteById(productId);
        }
        categoryRepository.deleteById(categoryId);
    }

    @Test
    @WithMockUser(roles = "OPERATOR")
    void lowStockReportIncludesProductsAtOrBelowMinimumAndExcludesProductsAboveIt()
            throws Exception {
        UUID atMinimumId = createProductWithStock("No limite", 5);
        UUID belowMinimumId = createProductWithStock("Abaixo do limite", 4);
        UUID aboveMinimumId = createProductWithStock("Acima do limite", 6);

        mockMvc.perform(get("/api/v1/inventory/low-stock"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$..productId", hasItem(atMinimumId.toString())))
                .andExpect(jsonPath("$..productId", hasItem(belowMinimumId.toString())))
                .andExpect(jsonPath("$..productId", not(hasItem(aboveMinimumId.toString()))));
    }

    private UUID createProductWithStock(String name, int quantity) {
        String sku = "LOW-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Category category = categoryRepository.findById(categoryId).orElseThrow();
        Product product = productRepository.save(new Product(
                sku, name, null, BigDecimal.ONE, category, 5));
        productIds.add(product.getId());
        inventoryService.registerEntry(product.getId(), new StockChangeRequest(quantity, null));
        return product.getId();
    }
}
