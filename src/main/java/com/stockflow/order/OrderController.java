package com.stockflow.order;

import com.stockflow.shared.api.PageResponse;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.format.annotation.DateTimeFormat;

@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "Pedidos", description = "Criação, acompanhamento e transição de pedidos.")
@SecurityRequirement(name = "bearerAuth")
public class OrderController {

    private final CustomerOrderService orderService;

    public OrderController(CustomerOrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @Operation(summary = "Criar pedido pendente", description = "Valida o saldo atual de cada item; o pedido pendente não reserva estoque.")
    public ResponseEntity<OrderResponse> create(@Valid @RequestBody CreateOrderRequest request) {
        OrderResponse response = orderService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/orders/" + response.id()))
                .body(response);
    }

    @GetMapping
    @Operation(summary = "Listar pedidos")
    public PageResponse<OrderResponse> findAll(
            @RequestParam(required = false) OrderStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return orderService.findAll(status, pageable);
    }

    @GetMapping("/summary")
    @Operation(summary = "Resumir pedidos por período", description = "Datas inclusivas no fuso de America/Sao_Paulo; receita considera pedidos confirmados.")
    public OrderPeriodSummary summarize(
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return orderService.summarize(from, to);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar pedido")
    public OrderResponse findById(@PathVariable UUID id) {
        return orderService.findById(id);
    }

    @PostMapping("/{id}/confirm")
    @Operation(summary = "Confirmar pedido", description = "Confere e baixa o estoque de todos os itens na mesma transação.")
    public OrderResponse confirm(@PathVariable UUID id) {
        return orderService.confirm(id);
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancelar pedido", description = "Devolve o estoque quando o pedido já havia sido confirmado.")
    public OrderResponse cancel(@PathVariable UUID id) {
        return orderService.cancel(id);
    }
}
