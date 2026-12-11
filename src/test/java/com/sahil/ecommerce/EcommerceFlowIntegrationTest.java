package com.sahil.ecommerce;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sahil.ecommerce.entity.Role;
import com.sahil.ecommerce.entity.User;
import com.sahil.ecommerce.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * End-to-end test of the main shopping flow against an in-memory H2 database:
 * register, log in, admin creates catalog data, customer carts and orders.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EcommerceFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void seedAdmin() {
        if (!userRepository.existsByEmail("admin@shop.test")) {
            userRepository.save(new User("Admin", "admin@shop.test",
                    passwordEncoder.encode("admin123"), Role.ADMIN));
        }
    }

    private String token(String email, String password) throws Exception {
        String body = """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("token").asText();
    }

    @Test
    void customerCanRegisterLoginAndSeeProfile() throws Exception {
        String register = """
                {"name":"Riya","email":"riya@example.com","password":"secret123"}
                """;
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(register))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.role").value("CUSTOMER"));

        String jwt = token("riya@example.com", "secret123");

        mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("riya@example.com"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));
    }

    @Test
    void registrationRejectsInvalidEmail() throws Exception {
        String register = """
                {"name":"Bad","email":"not-an-email","password":"secret123"}
                """;
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(register))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    @Test
    void customerCannotCreateProducts() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"Cust","email":"cust@example.com","password":"secret123"}
                        """));
        String jwt = token("cust@example.com", "secret123");

        String product = """
                {"name":"Phone","description":"x","price":100.00,"stockQuantity":5,"categoryId":1}
                """;
        mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(product))
                .andExpect(status().isForbidden());
    }

    @Test
    void fullShoppingFlowFromCatalogToOrder() throws Exception {
        String adminJwt = token("admin@shop.test", "admin123");

        // Admin creates a category.
        String catResponse = mockMvc.perform(post("/api/categories")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Electronics","description":"Gadgets"}
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long categoryId = objectMapper.readTree(catResponse).get("id").asLong();

        // Admin creates a product in that category.
        String prodResponse = mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Headphones","description":"Over-ear","price":1999.00,"stockQuantity":10,"categoryId":%d}
                                """.formatted(categoryId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoryName").value("Electronics"))
                .andReturn().getResponse().getContentAsString();
        long productId = objectMapper.readTree(prodResponse).get("id").asLong();

        // Products are publicly readable.
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(greaterThanOrEqualTo(1))));

        // A customer registers and logs in.
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"Sam","email":"sam@example.com","password":"secret123"}
                        """));
        String custJwt = token("sam@example.com", "secret123");

        // Add two units to the cart.
        mockMvc.perform(post("/api/cart/items")
                        .header("Authorization", "Bearer " + custJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":%d,"quantity":2}
                                """.formatted(productId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.total").value(3998.00));

        // Place the order.
        String orderResponse = mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + custJwt))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.totalAmount").value(3998.00))
                .andReturn().getResponse().getContentAsString();
        long orderId = objectMapper.readTree(orderResponse).get("id").asLong();

        // Stock was decremented from 10 to 8.
        mockMvc.perform(get("/api/products/" + productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stockQuantity").value(8));

        // Admin can move the order to PAID.
        mockMvc.perform(put("/api/admin/orders/" + orderId + "/status")
                        .header("Authorization", "Bearer " + adminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"PAID"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));

        // The customer sees the order in their history.
        mockMvc.perform(get("/api/orders").header("Authorization", "Bearer " + custJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value((int) orderId));
    }

    @Test
    void unauthenticatedCartAccessIsRejected() throws Exception {
        mockMvc.perform(get("/api/cart"))
                .andExpect(status().isForbidden());
    }
}
