package com.sahil.ecommerce.service;

import com.sahil.ecommerce.dto.OrderResponse;
import com.sahil.ecommerce.entity.*;
import com.sahil.ecommerce.exception.BadRequestException;
import com.sahil.ecommerce.exception.ResourceNotFoundException;
import com.sahil.ecommerce.repository.CartRepository;
import com.sahil.ecommerce.repository.OrderRepository;
import com.sahil.ecommerce.repository.ProductRepository;
import com.sahil.ecommerce.security.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final CurrentUserService currentUserService;

    public OrderService(OrderRepository orderRepository,
                        CartRepository cartRepository,
                        ProductRepository productRepository,
                        CurrentUserService currentUserService) {
        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.currentUserService = currentUserService;
    }

    /**
     * Converts the current user's cart into an order, decrementing stock and
     * capturing the unit price of each product at purchase time.
     */
    @Transactional
    public OrderResponse placeOrder() {
        User user = currentUserService.getCurrentUser();
        Cart cart = cartRepository.findByUserId(user.getId())
                .orElseThrow(() -> new BadRequestException("Your cart is empty"));

        if (cart.getItems().isEmpty()) {
            throw new BadRequestException("Your cart is empty");
        }

        Order order = new Order(user);
        BigDecimal total = BigDecimal.ZERO;

        for (CartItem item : cart.getItems()) {
            Product product = item.getProduct();
            if (item.getQuantity() > product.getStockQuantity()) {
                throw new BadRequestException("Only " + product.getStockQuantity() + " units of "
                        + product.getName() + " are in stock");
            }
            product.setStockQuantity(product.getStockQuantity() - item.getQuantity());
            productRepository.save(product);

            OrderItem orderItem = new OrderItem(product, item.getQuantity(), product.getPrice());
            order.addItem(orderItem);
            total = total.add(orderItem.getLineTotal());
        }

        order.setTotalAmount(total);
        Order saved = orderRepository.save(order);

        // Empty the cart once the order is placed.
        cart.getItems().clear();
        cartRepository.save(cart);

        return OrderResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> myOrders() {
        User user = currentUserService.getCurrentUser();
        return orderRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(OrderResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse getMyOrder(Long orderId) {
        User user = currentUserService.getCurrentUser();
        Order order = orderRepository.findByIdAndUserId(orderId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
        return OrderResponse.from(order);
    }

    // --- Admin operations ---

    @Transactional(readOnly = true)
    public List<OrderResponse> allOrders() {
        return orderRepository.findAll().stream().map(OrderResponse::from).toList();
    }

    @Transactional
    public OrderResponse updateStatus(Long orderId, OrderStatus status) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
        order.setStatus(status);
        return OrderResponse.from(orderRepository.save(order));
    }
}
