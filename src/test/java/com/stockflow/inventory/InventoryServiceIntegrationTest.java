package com.stockflow.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.stockflow.catalog.category.Category;
import com.stockflow.catalog.category.CategoryRepository;
import com.stockflow.catalog.product.Product;
import com.stockflow.catalog.product.ProductRepository;
import com.stockflow.partner.Partner;
import com.stockflow.partner.PartnerRepository;
import com.stockflow.partner.PartnerType;
import com.stockflow.shared.error.ConflictException;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest
class InventoryServiceIntegrationTest {

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private InventoryBalanceRepository balanceRepository;

    @Autowired
    private PartnerRepository partnerRepository;

    @MockitoSpyBean
    private StockMovementRepository movementRepository;

    private UUID productId;
    private UUID categoryId;
    private UUID supplierId;

    @BeforeEach
    void createFixtures() {
        Category category = categoryRepository.save(new Category("Teste " + UUID.randomUUID()));
        categoryId = category.getId();
        String sku = "TEST-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Product product = productRepository.save(new Product(
                sku, "Produto de teste", null, BigDecimal.ONE, category));
        productId = product.getId();
    }

    @AfterEach
    void removeFixtures() {
        movementRepository.deleteAll(movementRepository.findAllByProductIdOrderByOccurredAtDesc(productId));
        balanceRepository.deleteById(productId);
        productRepository.deleteById(productId);
        if (supplierId != null) {
            partnerRepository.deleteById(supplierId);
        }
        categoryRepository.deleteById(categoryId);
    }

    @Test
    void registersEntryAndAssociatesActiveSupplier() {
        Partner supplier = partnerRepository.save(new Partner(
                PartnerType.SUPPLIER, "Fornecedor de teste", null, null));
        supplierId = supplier.getId();

        InventoryBalanceResponse response = inventoryService.registerEntry(
                productId, new StockChangeRequest(8, supplierId));

        assertEquals(8, response.quantity());
        assertEquals(8, inventoryService.getBalance(productId).quantity());
        assertEquals(1, inventoryService.getMovements(productId).size());
        assertEquals(MovementType.MANUAL_ENTRY, inventoryService.getMovements(productId).getFirst().type());
        assertEquals(supplierId, inventoryService.getMovements(productId).getFirst().supplierId());
    }

    @Test
    void registersExitAndReducesBalance() {
        inventoryService.registerEntry(productId, new StockChangeRequest(8, null));

        InventoryBalanceResponse response = inventoryService.registerExit(
                productId, new StockExitRequest(3));

        assertEquals(5, response.quantity());
        assertEquals(2, inventoryService.getMovements(productId).size());
        assertEquals(MovementType.MANUAL_EXIT, inventoryService.getMovements(productId).getFirst().type());
    }

    @Test
    void rejectsExitAboveAvailableStockWithoutChangingBalanceOrHistory() {
        inventoryService.registerEntry(productId, new StockChangeRequest(4, null));

        assertThrows(ConflictException.class, () -> inventoryService.registerExit(
                productId, new StockExitRequest(5)));

        assertEquals(4, inventoryService.getBalance(productId).quantity());
        assertEquals(1, inventoryService.getMovements(productId).size());
    }

    @Test
    void rollsBackBalanceWhenEntryMovementCannotBePersisted() {
        doThrow(new IllegalStateException("Falha simulada ao salvar histórico"))
                .when(movementRepository).save(any(StockMovement.class));

        assertThrows(IllegalStateException.class, () -> inventoryService.registerEntry(
                productId, new StockChangeRequest(6, null)));

        assertEquals(0, inventoryService.getBalance(productId).quantity());
        assertEquals(0, inventoryService.getMovements(productId).size());
    }

    @Test
    void rollsBackExitWhenMovementCannotBePersisted() {
        inventoryService.registerEntry(productId, new StockChangeRequest(8, null));
        doThrow(new IllegalStateException("Falha simulada ao salvar histórico"))
                .when(movementRepository).save(any(StockMovement.class));

        assertThrows(IllegalStateException.class, () -> inventoryService.registerExit(
                productId, new StockExitRequest(3)));

        assertEquals(8, inventoryService.getBalance(productId).quantity());
        assertEquals(1, inventoryService.getMovements(productId).size());
    }

    @Test
    void rejectsMovementsForInactiveProducts() {
        Product product = productRepository.findById(productId).orElseThrow();
        product.deactivate();
        productRepository.save(product);

        assertThrows(ConflictException.class, () -> inventoryService.registerEntry(
                productId, new StockChangeRequest(2, null)));

        assertEquals(0, inventoryService.getBalance(productId).quantity());
        assertEquals(0, inventoryService.getMovements(productId).size());
    }

    @Test
    void concurrentExitsCannotOversellTheSameUnits() throws Exception {
        inventoryService.registerEntry(productId, new StockChangeRequest(5, null));
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<Boolean> first = executor.submit(() -> attemptExit(start));
            Future<Boolean> second = executor.submit(() -> attemptExit(start));
            start.countDown();

            int successfulExits = (first.get(10, TimeUnit.SECONDS) ? 1 : 0)
                    + (second.get(10, TimeUnit.SECONDS) ? 1 : 0);

            assertEquals(1, successfulExits);
            assertEquals(1, inventoryService.getBalance(productId).quantity());
            assertEquals(2, inventoryService.getMovements(productId).size());
        } finally {
            executor.shutdownNow();
        }
    }

    private boolean attemptExit(CountDownLatch start) throws InterruptedException {
        start.await();
        try {
            inventoryService.registerExit(productId, new StockExitRequest(4));
            return true;
        } catch (ConflictException exception) {
            return false;
        }
    }
}
