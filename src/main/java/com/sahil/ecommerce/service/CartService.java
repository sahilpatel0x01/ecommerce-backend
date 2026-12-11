package com.sahil.ecommerce.service;

import com.sahil.ecommerce.dto.AddToCartRequest;
import com.sahil.ecommerce.dto.CartResponse;
import com.sahil.ecommerce.entity.*;
import com.sahil.ecommerce.exception.BadRequestException;
import com.sahil.ecommerce.exception.ResourceNotFoundException;
import com.sahil.ecommerce.repository.CartRepository;
import com.sahil.ecommerce.repository.ProductRepository;
import com.sahil.ecommerce.security.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartService {

    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final CurrentUserService currentUserService;

    public CartService(CartRepository cartRepository,
                       ProductRepository productRepository,
                       CurrentUserService currentUserService) {
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.currentUserService = currentUserService;
    }

    @Transactional
    public CartResponse getCart() {
        return CartResponse.from(getOrCreateCart());
    }

    @Transactional
    public CartResponse addItem(AddToCartRequest request) {
        Cart cart = getOrCreateCart();
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Product", request.productId()));

        if (request.quantity() > product.getStockQuantity()) {
            throw new BadRequestException("Only " + product.getStockQuantity() + " units of "
                    + product.getName() + " are in stock");
        }

        CartItem existing = cart.getItems().stream()
                .filter(i -> i.getProduct().getId().equals(product.getId()))
                .findFirst()
                .orElse(null);

        if (existing != null) {
            existing.setQuantity(existing.getQuantity() + request.quantity());
        } else {
            cart.getItems().add(new CartItem(cart, product, request.quantity()));
        }

        return CartResponse.from(cartRepository.save(cart));
    }

    @Transactional
    public CartResponse removeItem(Long productId) {
        Cart cart = getOrCreateCart();
        boolean removed = cart.getItems().removeIf(i -> i.getProduct().getId().equals(productId));
        if (!removed) {
            throw new ResourceNotFoundException("No cart item for product id " + productId);
        }
        return CartResponse.from(cartRepository.save(cart));
    }

    @Transactional
    public void clearCart() {
        Cart cart = getOrCreateCart();
        cart.getItems().clear();
        cartRepository.save(cart);
    }

    private Cart getOrCreateCart() {
        User user = currentUserService.getCurrentUser();
        return cartRepository.findByUserId(user.getId())
                .orElseGet(() -> cartRepository.save(new Cart(user)));
    }
}
