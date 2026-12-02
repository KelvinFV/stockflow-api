package com.stockflow.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.stockflow.catalog.category.Category;
import com.stockflow.catalog.category.CategoryRepository;
import com.stockflow.catalog.product.Product;
import com.stockflow.catalog.product.ProductRepository;
import com.stockflow.inventory.InventoryBalanceRepository;
import com.stockflow.inventory.InventoryService;
import com.stockflow.inventory.MovementType;
import com.stockflow.inventory.StockChangeRequest;
import com.stockflow.inventory.StockExitRequest;
import com.stockflow.inventory.StockMovement;
import com.stockflow.inventory.StockMovementRepository;
import com.stockflow.partner.Partner;
import com.stockflow.partner.PartnerRepository;
import com.stockflow.partner.PartnerType;
import com.stockflow.shared.error.ConflictException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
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
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CustomerOrderServiceIntegrationTest {

    @Autowired
    private CustomerOrderService orderService;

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

    @Autowired
    private CustomerOrderRepository orderRepository;

    @Autowired
    private MockMvc mockMvc;

    @MockitoSpyBean
    private StockMovementRepository movementRepository;

    private final List<UUID> productIds = new ArrayList<>();
    private final List<UUID> orderIds = new ArrayList<>();
    private UUID categoryId;
    private UUID customerId;
    private UUID productId;

    @BeforeEach
    void createFixtures() {
        Category category = categoryRepository.save(new Category("Pedidos " + UUID.randomUUID()));
        categoryId = category.getId();
        Partner customer = partnerRepository.save(new Partner(
                PartnerType.CUSTOMER, "Cliente de teste", null, null));
        customerId = customer.getId();
        productId = createProduct(new BigDecimal("19.90"));
        inventoryService.registerEntry(productId, new StockChangeRequest(10, null));
    }

    @AfterEach
    void removeFixtures() {
        for (UUID id : productIds) {
            movementRepository.deleteAll(movementRepository.findAllByProductIdOrderByOccurredAtDesc(id));
        }
        for (UUID id : orderIds) {
            orderRepository.deleteById(id);
        }
        for (UUID id : productIds) {
            balanceRepository.deleteById(id);
            productRepository.deleteById(id);
        }
        partnerRepository.deleteById(customerId);
        categoryRepository.deleteById(categoryId);
    }

    @Test
    void createsPendingOrderWithServerCalculatedPriceSnapshotWithoutReservingStock() {
        OrderResponse pending = createOrder(2);
        Product product = productRepository.findById(productId).orElseThrow();
        Category category = categoryRepository.findById(categoryId).orElseThrow();
        product.update(product.getSku(), product.getName(), product.getDescription(),
                new BigDecimal("29.90"), category);
        productRepository.save(product);

        OrderResponse readAgain = orderService.findById(pending.id());

        assertEquals(OrderStatus.PENDING, pending.status());
        assertEquals(new BigDecimal("39.80"), pending.total());
        assertEquals(new BigDecimal("19.90"), readAgain.items().getFirst().unitPrice());
        assertEquals(10, inventoryService.getBalance(productId).quantity());
    }

    @Test
    void confirmsOrderAndRecordsSaleMovementInOneFlow() {
        OrderResponse pending = createOrder(3);

        OrderResponse confirmed = orderService.confirm(pending.id());

        assertEquals(OrderStatus.CONFIRMED, confirmed.status());
        assertEquals(7, inventoryService.getBalance(productId).quantity());
        StockMovement sale = movementsOfType(MovementType.SALE).getFirst();
        assertEquals(pending.id(), sale.getOrderId());
        assertEquals(3, sale.getQuantity());
    }

    @Test
    void rejectsConfirmationWhenAnyOrderItemLacksStockWithoutPartialDeduction() {
        UUID secondProductId = createProduct(new BigDecimal("5.00"));
        inventoryService.registerEntry(secondProductId, new StockChangeRequest(2, null));
        OrderResponse pending = createOrder(List.of(
                new CreateOrderItemRequest(productId, 2),
                new CreateOrderItemRequest(secondProductId, 2)));
        inventoryService.registerExit(secondProductId, new StockExitRequest(1));

        assertThrows(ConflictException.class, () -> orderService.confirm(pending.id()));

        assertEquals(OrderStatus.PENDING, orderService.findById(pending.id()).status());
        assertEquals(10, inventoryService.getBalance(productId).quantity());
        assertEquals(1, inventoryService.getBalance(secondProductId).quantity());
        assertEquals(0, movementsOfType(MovementType.SALE).size());
    }

    @Test
    void cancellationOfPendingOrderDoesNotChangeStock() {
        OrderResponse pending = createOrder(3);

        OrderResponse cancelled = orderService.cancel(pending.id());

        assertEquals(OrderStatus.CANCELLED, cancelled.status());
        assertEquals(10, inventoryService.getBalance(productId).quantity());
        assertEquals(0, movementsOfType(MovementType.SALE).size());
        assertEquals(0, movementsOfType(MovementType.CANCELLATION_RETURN).size());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void cancelEndpointChangesOnlyTheOrderInThePath() throws Exception {
        OrderResponse orderToCancel = createOrder(2);
        OrderResponse orderToKeepPending = createOrder(1);

        mockMvc.perform(post("/api/v1/orders/{id}/cancel", orderToCancel.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orderToCancel.id().toString()))
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertEquals(OrderStatus.CANCELLED, orderService.findById(orderToCancel.id()).status());
        assertEquals(OrderStatus.PENDING, orderService.findById(orderToKeepPending.id()).status());
        assertEquals(10, inventoryService.getBalance(productId).quantity());
    }

    @Test
    void cancellationOfConfirmedOrderReturnsStockAndRecordsMovement() {
        OrderResponse pending = createOrder(3);
        orderService.confirm(pending.id());

        OrderResponse cancelled = orderService.cancel(pending.id());

        assertEquals(OrderStatus.CANCELLED, cancelled.status());
        assertEquals(10, inventoryService.getBalance(productId).quantity());
        assertEquals(1, movementsOfType(MovementType.SALE).size());
        StockMovement returned = movementsOfType(MovementType.CANCELLATION_RETURN).getFirst();
        assertEquals(pending.id(), returned.getOrderId());
        assertEquals(3, returned.getQuantity());
    }

    @Test
    void repeatedConfirmationOrCancellationCannotDuplicateMovements() {
        OrderResponse pending = createOrder(3);
        orderService.confirm(pending.id());

        assertThrows(ConflictException.class, () -> orderService.confirm(pending.id()));
        assertEquals(7, inventoryService.getBalance(productId).quantity());
        assertEquals(1, movementsOfType(MovementType.SALE).size());

        orderService.cancel(pending.id());
        assertThrows(ConflictException.class, () -> orderService.cancel(pending.id()));
        assertEquals(10, inventoryService.getBalance(productId).quantity());
        assertEquals(1, movementsOfType(MovementType.CANCELLATION_RETURN).size());
    }

    @Test
    void rollsBackConfirmationWhenSaleMovementCannotBeSaved() {
        OrderResponse pending = createOrder(3);
        doThrow(new IllegalStateException("Falha simulada ao salvar histórico"))
                .when(movementRepository).save(any(StockMovement.class));

        assertThrows(IllegalStateException.class, () -> orderService.confirm(pending.id()));

        assertEquals(OrderStatus.PENDING, orderService.findById(pending.id()).status());
        assertEquals(10, inventoryService.getBalance(productId).quantity());
        assertEquals(0, movementsOfType(MovementType.SALE).size());
    }

    @Test
    void rollsBackCancellationWhenReturnMovementCannotBeSaved() {
        OrderResponse pending = createOrder(3);
        orderService.confirm(pending.id());
        doThrow(new IllegalStateException("Falha simulada ao salvar histórico"))
                .when(movementRepository).save(any(StockMovement.class));

        assertThrows(IllegalStateException.class, () -> orderService.cancel(pending.id()));

        assertEquals(OrderStatus.CONFIRMED, orderService.findById(pending.id()).status());
        assertEquals(7, inventoryService.getBalance(productId).quantity());
        assertEquals(0, movementsOfType(MovementType.CANCELLATION_RETURN).size());
    }

    @Test
    void simultaneousConfirmationsOfSameOrderOnlyDeductStockOnce() throws Exception {
        OrderResponse pending = createOrder(4);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<Boolean> first = executor.submit(() -> attemptConfirm(pending.id(), start));
            Future<Boolean> second = executor.submit(() -> attemptConfirm(pending.id(), start));
            start.countDown();
            int successfulConfirmations = (first.get(10, TimeUnit.SECONDS) ? 1 : 0)
                    + (second.get(10, TimeUnit.SECONDS) ? 1 : 0);

            assertEquals(1, successfulConfirmations);
            assertEquals(6, inventoryService.getBalance(productId).quantity());
            assertEquals(1, movementsOfType(MovementType.SALE).size());
        } finally {
            executor.shutdownNow();
        }
    }

    private UUID createProduct(BigDecimal unitPrice) {
        String sku = "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Product product = productRepository.save(new Product(
                sku, "Produto para pedido", null, unitPrice,
                categoryRepository.findById(categoryId).orElseThrow()));
        productIds.add(product.getId());
        return product.getId();
    }

    private OrderResponse createOrder(int quantity) {
        return createOrder(List.of(new CreateOrderItemRequest(productId, quantity)));
    }

    private OrderResponse createOrder(List<CreateOrderItemRequest> items) {
        OrderResponse order = orderService.create(new CreateOrderRequest(customerId, items));
        orderIds.add(order.id());
        return order;
    }

    private List<StockMovement> movementsOfType(MovementType type) {
        return movementRepository.findAllByProductIdOrderByOccurredAtDesc(productId).stream()
                .filter(movement -> movement.getType() == type).toList();
    }

    private boolean attemptConfirm(UUID orderId, CountDownLatch start) throws InterruptedException {
        start.await();
        try {
            orderService.confirm(orderId);
            return true;
        } catch (ConflictException exception) {
            return false;
        }
    }
}
