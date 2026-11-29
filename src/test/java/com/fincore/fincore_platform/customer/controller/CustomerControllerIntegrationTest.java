package com.fincore.fincore_platform.customer.controller;

import com.fincore.fincore_platform.common.constant.RequestMappingConstant;
import com.fincore.fincore_platform.customer.dto.CustomerRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CustomerControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("POST /api/v1/customers — should create and return customer")
    void shouldCreateCustomer() throws Exception {
        CustomerRequest request = CustomerRequest.builder()
                .firstName("John")
                .lastName("Doe")
                .email("john_" + System.nanoTime() + "@example.com") // unique per test run
                .phone("+94123456789")
                .build();

        mockMvc.perform(post(RequestMappingConstant.CUSTOMERS_API)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").exists())
                .andExpect(jsonPath("$.data.firstName").value("John"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

    }

    @Test
    @DisplayName("POST /api/v1/customers — should reject invalid email")
    void shouldRejectInvalidEmail() throws Exception {
        CustomerRequest request = CustomerRequest.builder()
                .firstName("Test")
                .lastName("User")
                .email("not-an-email")
                .build();

        mockMvc.perform(post(RequestMappingConstant.CUSTOMERS_API)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("POST /api/v1/customers — should reject duplicate email")
    void shouldRejectDuplicateEmail() throws Exception {
        String email = "duplicate_" + System.nanoTime() + "@example.com";

        CustomerRequest request = CustomerRequest.builder()
                .firstName("First")
                .lastName("User")
                .email(email)
                .build();

        // First request succeeds
        mockMvc.perform(post(RequestMappingConstant.CUSTOMERS_API)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        // Second request with same email fails
        mockMvc.perform(post(RequestMappingConstant.CUSTOMERS_API)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("DUPLICATE_RESOURCE"));
    }

    @Test
    @DisplayName("GET /api/v1/customers/{id} — should return 404 for unknown customer")
    void shouldReturn404ForUnknownCustomer() throws Exception {
        mockMvc.perform(get(RequestMappingConstant.CUSTOMERS_API + "/00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    @DisplayName("GET /api/v1/customers — should return paginated results")
    void shouldReturnPaginatedCustomers() throws Exception {
        mockMvc.perform(get(RequestMappingConstant.CUSTOMERS_API)
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.data.pageable").exists());
    }
}
