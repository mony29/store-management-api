package store_management_system.demo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import store_management_system.demo.entity.Product;
import store_management_system.demo.repository.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class StoreCheckoutIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private ProductRepository productRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private StockMovementRepository stockMovementRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private UserRepository userRepository;

    @BeforeEach
    void cleanDatabase() {
        stockMovementRepository.deleteAll();
        orderRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void fullPosCheckoutFlow_deductsStockAndLogsMovement() throws Exception {
        // 1. Register a MANAGER to set up catalog
        String managerToken = registerAndGetToken("Manager User", "manager@store.com", "MANAGER");

        // 2. Create Category
        MvcResult catResult = mockMvc.perform(post("/api/categories")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "Coffee", "description": "Hot & Iced Coffee" }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        Long categoryId = objectMapper.readTree(catResult.getResponse().getContentAsString()).get("id").asLong();

        // 3. Create Product with 10 units in stock
        MvcResult prodResult = mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "categoryId": %d,
                                  "sku": "ESP-001",
                                  "name": "Espresso",
                                  "unitPrice": 2.00,
                                  "costPrice": 0.60,
                                  "initialStock": 10
                                }
                                """.formatted(categoryId)))
                .andExpect(status().isCreated())
                .andReturn();
        Long productId = objectMapper.readTree(prodResult.getResponse().getContentAsString()).get("id").asLong();

        // 4. Register a CASHIER & verify CASHIER cannot create products (403 Forbidden)
        String cashierToken = registerAndGetToken("Cashier User", "cashier@store.com", "CASHIER");

        mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + cashierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "sku": "FORBIDDEN", "name": "Blocked", "unitPrice": 1.00, "costPrice": 0.50 }
                                """))
                .andExpect(status().isForbidden());

        // 5. Cashier rings up an Order for 3 Espressos
        mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + cashierToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "paymentMethod": "KHQR",
                                  "items": [ { "productId": %d, "quantity": 3 } ]
                                }
                                """.formatted(productId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(6.00))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // 6. Verify PostgreSQL state: Stock dropped from 10 -> 7 & 1 SALE audit log exists
        Product updatedProduct = productRepository.findById(productId).orElseThrow();
        assertThat(updatedProduct.getStockQuantity()).isEqualTo(7);
        assertThat(stockMovementRepository.count()).isEqualTo(1);
    }

    @Test
    void checkoutWithInsufficientStock_rollsBackTransaction() throws Exception {
        String managerToken = registerAndGetToken("Manager", "mgr2@store.com", "MANAGER");

        MvcResult prodResult = mockMvc.perform(post("/api/products")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "sku": "LIMITED-01", "name": "Rare Bean", "unitPrice": 15.00, "costPrice": 8.00, "initialStock": 2 }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        Long productId = objectMapper.readTree(prodResult.getResponse().getContentAsString()).get("id").asLong();

        // Try ordering 5 units when only 2 exist -> Expect 422 Unprocessable Content
        mockMvc.perform(post("/api/orders")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "paymentMethod": "CASH",
                                  "items": [ { "productId": %d, "quantity": 5 } ]
                                }
                                """.formatted(productId)))
                .andExpect(status().isUnprocessableContent());

        // Verify transaction rolled back: stock is still 2 and 0 orders saved
        assertThat(productRepository.findById(productId).orElseThrow().getStockQuantity()).isEqualTo(2);
        assertThat(orderRepository.count()).isZero();
    }

    private String registerAndGetToken(String fullName, String email, String role) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "fullName": "%s", "email": "%s", "password": "password123", "role": "%s" }
                                """.formatted(fullName, email, role)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("token").asText();
    }
}
