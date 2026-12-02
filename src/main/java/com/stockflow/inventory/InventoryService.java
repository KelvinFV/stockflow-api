package com.stockflow.inventory;

import com.stockflow.catalog.product.Product;
import com.stockflow.catalog.product.ProductRepository;
import com.stockflow.partner.Partner;
import com.stockflow.partner.PartnerRepository;
import com.stockflow.partner.PartnerType;
import com.stockflow.shared.error.ConflictException;
import com.stockflow.shared.error.ResourceNotFoundException;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

    private final ProductRepository productRepository;
    private final InventoryBalanceRepository balanceRepository;
    private final StockMovementRepository movementRepository;
    private final PartnerRepository partnerRepository;

    public InventoryService(ProductRepository productRepository,
            InventoryBalanceRepository balanceRepository,
            StockMovementRepository movementRepository,
            PartnerRepository partnerRepository) {
        this.productRepository = productRepository;
        this.balanceRepository = balanceRepository;
        this.movementRepository = movementRepository;
        this.partnerRepository = partnerRepository;
    }

    @Transactional(readOnly = true)
    public InventoryBalanceResponse getBalance(UUID productId) {
        ensureProductExists(productId);
        return balanceRepository.findById(productId).map(InventoryBalanceResponse::from)
                .orElseGet(() -> InventoryBalanceResponse.empty(productId));
    }

    @Transactional(readOnly = true)
    public List<StockMovementResponse> getMovements(UUID productId) {
        ensureProductExists(productId);
        return movementRepository.findAllByProductIdOrderByOccurredAtDesc(productId).stream()
                .map(StockMovementResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<LowStockProductResponse> findLowStockProducts() {
        return balanceRepository.findLowStockProducts();
    }

    @Transactional
    public InventoryBalanceResponse registerEntry(UUID productId, StockChangeRequest request) {
        lockActiveProduct(productId);
        UUID requestedSupplierId = request.supplierId();
        UUID supplierId = null;
        if (requestedSupplierId != null) {
            Partner supplier = partnerRepository.findByIdAndTypeAndActiveTrue(
                    requestedSupplierId, PartnerType.SUPPLIER)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Fornecedor ativo não encontrado: " + requestedSupplierId));
            supplierId = supplier.getId();
        }
        InventoryBalance balance = getOrCreateBalance(productId);
        if (request.quantity() > Integer.MAX_VALUE - balance.getQuantity()) {
            throw new ConflictException("O saldo ultrapassaria o limite de unidades permitido.");
        }
        balance.add(request.quantity());
        balance = balanceRepository.save(balance);
        movementRepository.save(new StockMovement(
                productId, MovementType.MANUAL_ENTRY, request.quantity(), supplierId));
        return InventoryBalanceResponse.from(balance);
    }

    @Transactional
    public InventoryBalanceResponse registerExit(UUID productId, StockExitRequest request) {
        lockActiveProduct(productId);
        InventoryBalance balance = getOrCreateBalance(productId);
        if (balance.getQuantity() < request.quantity()) {
            throw new ConflictException("Estoque insuficiente para registrar a saída.");
        }
        balance.subtract(request.quantity());
        balance = balanceRepository.save(balance);
        movementRepository.save(new StockMovement(
                productId, MovementType.MANUAL_EXIT, request.quantity(), null));
        return InventoryBalanceResponse.from(balance);
    }

    private InventoryBalance getOrCreateBalance(UUID productId) {
        return balanceRepository.findById(productId)
                .orElseGet(() -> new InventoryBalance(productId));
    }

    private void lockActiveProduct(UUID productId) {
        Product product = productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Produto não encontrado: " + productId));
        if (!product.isActive()) {
            throw new ConflictException("Não é possível movimentar o estoque de um produto inativo.");
        }
    }

    private void ensureProductExists(UUID productId) {
        if (!productRepository.existsById(productId)) {
            throw new ResourceNotFoundException("Produto não encontrado: " + productId);
        }
    }
}
