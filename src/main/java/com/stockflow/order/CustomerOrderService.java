package com.stockflow.order;

import com.stockflow.catalog.product.Product;
import com.stockflow.catalog.product.ProductRepository;
import com.stockflow.inventory.InventoryBalance;
import com.stockflow.inventory.InventoryBalanceRepository;
import com.stockflow.inventory.MovementType;
import com.stockflow.inventory.StockMovement;
import com.stockflow.inventory.StockMovementRepository;
import com.stockflow.partner.PartnerRepository;
import com.stockflow.partner.PartnerType;
import com.stockflow.shared.api.PageResponse;
import com.stockflow.shared.error.ConflictException;
import com.stockflow.shared.error.InvalidRequestException;
import com.stockflow.shared.error.ResourceNotFoundException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerOrderService {

    private static final ZoneId REPORT_ZONE = ZoneId.of("America/Sao_Paulo");

    private final CustomerOrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final PartnerRepository partnerRepository;
    private final InventoryBalanceRepository balanceRepository;
    private final StockMovementRepository movementRepository;

    public CustomerOrderService(CustomerOrderRepository orderRepository,
            ProductRepository productRepository,
            PartnerRepository partnerRepository,
            InventoryBalanceRepository balanceRepository,
            StockMovementRepository movementRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.partnerRepository = partnerRepository;
        this.balanceRepository = balanceRepository;
        this.movementRepository = movementRepository;
    }

    @Transactional
    public OrderResponse create(CreateOrderRequest request) {
        partnerRepository.findByIdAndTypeAndActiveTrue(request.customerId(), PartnerType.CUSTOMER)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Cliente ativo não encontrado: " + request.customerId()));

        CustomerOrder order = new CustomerOrder(request.customerId());
        Set<UUID> productIds = new HashSet<>();
        for (CreateOrderItemRequest item : request.items()) {
            if (!productIds.add(item.productId())) {
                throw new ConflictException("Um produto não pode aparecer mais de uma vez no pedido.");
            }
        }

        List<CreateOrderItemRequest> sortedItems = request.items().stream()
                .sorted(Comparator.comparing(CreateOrderItemRequest::productId))
                .toList();
        for (CreateOrderItemRequest item : sortedItems) {
            Product product = productRepository.findByIdForUpdate(item.productId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Produto não encontrado: " + item.productId()));
            if (!product.isActive()) {
                throw new ConflictException("Produto inativo não pode ser incluído em um pedido.");
            }
            int available = balanceRepository.findById(product.getId())
                    .map(InventoryBalance::getQuantity)
                    .orElse(0);
            if (item.quantity() > available) {
                throw new ConflictException("Estoque insuficiente para " + product.getName()
                        + ". Disponível: " + available + " unidade(s).");
            }
            order.addItem(product.getId(), item.quantity(), product.getUnitPrice());
        }
        return OrderResponse.from(orderRepository.save(order));
    }

    @Transactional(readOnly = true)
    public OrderResponse findById(UUID id) {
        return OrderResponse.from(getDetailedOrder(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> findAll(OrderStatus status, Pageable pageable) {
        Page<OrderResponse> page = orderRepository.findAllByStatus(status, pageable).map(OrderResponse::from);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public OrderPeriodSummary summarize(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new InvalidRequestException("A data inicial deve ser anterior ou igual à data final.");
        }
        var start = from.atStartOfDay(REPORT_ZONE).toInstant();
        var end = to.plusDays(1).atStartOfDay(REPORT_ZONE).toInstant();
        long pending = 0;
        long confirmed = 0;
        long cancelled = 0;
        BigDecimal confirmedRevenue = BigDecimal.ZERO;

        for (OrderStatusPeriodAggregate aggregate : orderRepository.summarizeByCreatedAt(start, end)) {
            switch (aggregate.status()) {
                case PENDING -> pending = aggregate.orderCount();
                case CONFIRMED -> {
                    confirmed = aggregate.orderCount();
                    confirmedRevenue = aggregate.orderValue();
                }
                case CANCELLED -> cancelled = aggregate.orderCount();
            }
        }

        return new OrderPeriodSummary(from, to, pending + confirmed + cancelled,
                pending, confirmed, cancelled, confirmedRevenue);
    }

    @Transactional
    public OrderResponse confirm(UUID id) {
        CustomerOrder order = getOrderForUpdate(id);
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new ConflictException("Somente pedidos pendentes podem ser confirmados.");
        }

        List<CustomerOrderItem> items = sortedItems(order);
        lockProducts(items, true);
        Map<UUID, InventoryBalance> balances = loadBalances(items);
        for (CustomerOrderItem item : items) {
            InventoryBalance balance = balances.get(item.getProductId());
            if (balance.getQuantity() < item.getQuantity()) {
                throw new ConflictException(
                        "Estoque insuficiente para o produto " + item.getProductId() + ".");
            }
        }

        for (CustomerOrderItem item : items) {
            InventoryBalance balance = balances.get(item.getProductId());
            balance.subtract(item.getQuantity());
            balanceRepository.save(balance);
            movementRepository.save(new StockMovement(item.getProductId(), MovementType.SALE,
                    item.getQuantity(), null, order.getId()));
        }
        order.confirm();
        return OrderResponse.from(order);
    }

    @Transactional
    public OrderResponse cancel(UUID id) {
        CustomerOrder order = getOrderForUpdate(id);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new ConflictException("O pedido já está cancelado.");
        }
        if (order.getStatus() == OrderStatus.PENDING) {
            order.cancel();
            return OrderResponse.from(order);
        }

        List<CustomerOrderItem> items = sortedItems(order);
        lockProducts(items, false);
        Map<UUID, InventoryBalance> balances = loadBalances(items);
        for (CustomerOrderItem item : items) {
            InventoryBalance balance = balances.get(item.getProductId());
            if (item.getQuantity() > Integer.MAX_VALUE - balance.getQuantity()) {
                throw new ConflictException("A devolução ultrapassaria o limite de unidades permitido.");
            }
        }

        for (CustomerOrderItem item : items) {
            InventoryBalance balance = balances.get(item.getProductId());
            balance.add(item.getQuantity());
            balanceRepository.save(balance);
            movementRepository.save(new StockMovement(item.getProductId(),
                    MovementType.CANCELLATION_RETURN, item.getQuantity(), null, order.getId()));
        }
        order.cancel();
        return OrderResponse.from(order);
    }

    private CustomerOrder getDetailedOrder(UUID id) {
        return orderRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido não encontrado: " + id));
    }

    private CustomerOrder getOrderForUpdate(UUID id) {
        return orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido não encontrado: " + id));
    }

    private List<CustomerOrderItem> sortedItems(CustomerOrder order) {
        return order.getItems().stream()
                .sorted(Comparator.comparing(CustomerOrderItem::getProductId)).toList();
    }

    private void lockProducts(List<CustomerOrderItem> items, boolean requireActive) {
        for (CustomerOrderItem item : items) {
            Product product = productRepository.findByIdForUpdate(item.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Produto não encontrado: " + item.getProductId()));
            if (requireActive && !product.isActive()) {
                throw new ConflictException("Produto inativo não pode ter o pedido confirmado.");
            }
        }
    }

    private Map<UUID, InventoryBalance> loadBalances(List<CustomerOrderItem> items) {
        Map<UUID, InventoryBalance> balances = new HashMap<>();
        for (CustomerOrderItem item : items) {
            InventoryBalance balance = balanceRepository.findById(item.getProductId())
                    .orElseThrow(() -> new ConflictException(
                            "Não há saldo cadastrado para o produto " + item.getProductId() + "."));
            balances.put(item.getProductId(), balance);
        }
        return balances;
    }
}
