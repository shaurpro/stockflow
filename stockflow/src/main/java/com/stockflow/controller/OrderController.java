package com.stockflow.controller;

import com.stockflow.dto.CreateOrderRequest;
import com.stockflow.dto.OrderResponse;
import com.stockflow.service.OrderService;
import com.stockflow.service.OrderService.PlaceResult;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final OrderService orders;

    public OrderController(OrderService orders) {
        this.orders = orders;
    }

    /** 201 for a new order, 200 when the same key was seen before. */
    @PostMapping
    public ResponseEntity<OrderResponse> place(@RequestHeader("Idempotency-Key") String idempotencyKey,
                                               @Valid @RequestBody CreateOrderRequest request) {
        PlaceResult result = orders.place(idempotencyKey, request.items());
        OrderResponse body = OrderResponse.from(result.order());
        return result.created()
                ? ResponseEntity.created(URI.create("/orders/" + body.id())).body(body)
                : ResponseEntity.ok(body);
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable("id") long id) {
        return OrderResponse.from(orders.get(id));
    }

    @PostMapping("/{id}/cancel")
    public OrderResponse cancel(@PathVariable("id") long id) {
        return OrderResponse.from(orders.cancel(id));
    }
}
