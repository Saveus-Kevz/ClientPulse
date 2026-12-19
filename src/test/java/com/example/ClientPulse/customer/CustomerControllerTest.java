package com.example.ClientPulse.customer;

import com.example.ClientPulse.security.JwtService;
import com.example.ClientPulse.user.Role;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CustomerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private CustomerRepository customerRepository;

    @Test
    void createReturns201WithLocationAndDefaults() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/customers")
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Acme Corp", null, null, null, null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.name").value("Acme Corp"))
                .andExpect(jsonPath("$.email").value(nullValue()))
                .andExpect(jsonPath("$.phone").value(nullValue()))
                .andExpect(jsonPath("$.status").value("LEAD"))
                .andExpect(jsonPath("$.notes").value(nullValue()))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty())
                .andReturn();

        String id = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION))
                .endsWith("/api/customers/" + id);
    }

    @Test
    void createEchoesAllFieldsWithLowercasedEmail() throws Exception {
        mockMvc.perform(post("/api/customers")
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Acme Corp", "INFO@ACME.COM", "+1 (555) 010-0100", "ACTIVE", "VIP")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Acme Corp"))
                .andExpect(jsonPath("$.email").value("info@acme.com"))
                .andExpect(jsonPath("$.phone").value("+1 (555) 010-0100"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.notes").value("VIP"));
    }

    @Test
    void createRejectsDuplicateEmail() throws Exception {
        persist("First", "dup@example.com", null, null, null);

        mockMvc.perform(post("/api/customers")
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Second", "DUP@example.com", null, null, null)))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.title").value("Customer Email Already Exists"))
                .andExpect(jsonPath("$.detail").value("A customer with this email already exists"));
    }

    @Test
    void createRejectsInvalidPayloadWithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/customers")
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("  ", "not-an-email", "call-me", null, "n".repeat(2001))))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Validation Failed"))
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.phone").exists())
                .andExpect(jsonPath("$.errors.notes").exists());
    }

    @Test
    void createRejectsUnknownStatusWithFieldError() throws Exception {
        mockMvc.perform(post("/api/customers")
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Acme", null, null, "UNKNOWN", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.status").exists());
    }

    @Test
    void createWithoutTokenReturns401() throws Exception {
        mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Acme", null, null, null, null)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listReturnsDefaultPageOfFifteen() throws Exception {
        for (int i = 1; i <= 20; i++) {
            persist("Customer %02d".formatted(i), null, null, null, null);
        }

        mockMvc.perform(get("/api/customers")
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(15))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(15))
                .andExpect(jsonPath("$.totalElements").value(20))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void listSearchesNameEmailAndPhoneAndFiltersStatus() throws Exception {
        persist("Acme Corp", "info@acme.com", "+1 555 0100", CustomerStatus.ACTIVE, null);
        persist("Beta LLC", "hello@beta.io", "+1 444 0200", CustomerStatus.LEAD, null);

        mockMvc.perform(get("/api/customers")
                        .param("q", "  ACME  ")
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Acme Corp"));

        mockMvc.perform(get("/api/customers")
                        .param("q", "info@")
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value("info@acme.com"));

        mockMvc.perform(get("/api/customers")
                        .param("q", "555")
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Acme Corp"));

        mockMvc.perform(get("/api/customers")
                        .param("status", "LEAD")
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Beta LLC"));
    }

    @Test
    void listRejectsUnknownStatusAndUnsupportedSort() throws Exception {
        mockMvc.perform(get("/api/customers")
                        .param("status", "UNKNOWN")
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.detail").value(containsString("status")));

        mockMvc.perform(get("/api/customers")
                        .param("sort", "passwordHash")
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid Query"))
                .andExpect(jsonPath("$.detail").value(containsString("passwordHash")));
    }

    @Test
    void getReturnsCustomerAndUnknownReturns404() throws Exception {
        Customer customer = persist("Acme Corp", "info@acme.com", null, CustomerStatus.ACTIVE, null);

        mockMvc.perform(get("/api/customers/{id}", customer.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(customer.getId().toString()))
                .andExpect(jsonPath("$.name").value("Acme Corp"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(get("/api/customers/{id}", UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Customer Not Found"));
    }

    @Test
    void malformedUuidReturns400() throws Exception {
        mockMvc.perform(get("/api/customers/not-a-uuid")
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.detail").value(containsString("id")));
    }

    @Test
    void updateReplacesCustomerAndUnknownReturns404() throws Exception {
        Customer customer = persist("Acme", "info@acme.com", "+1 555", CustomerStatus.ACTIVE, "VIP");

        mockMvc.perform(put("/api/customers/{id}", customer.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Acme Updated", null, null, null, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Acme Updated"))
                .andExpect(jsonPath("$.email").value(nullValue()))
                .andExpect(jsonPath("$.phone").value(nullValue()))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.notes").value(nullValue()));

        mockMvc.perform(put("/api/customers/{id}", UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("Acme", null, null, null, null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Customer Not Found"));
    }

    @Test
    void userCannotDeleteExistingOrUnknownId() throws Exception {
        Customer customer = persist("Acme", null, null, null, null);

        mockMvc.perform(delete("/api/customers/{id}", customer.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.detail").value("Access denied"));

        assertThat(customerRepository.findById(customer.getId())).isPresent();

        mockMvc.perform(delete("/api/customers/{id}", UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Forbidden"));
    }

    @Test
    void adminDeletesExistingAndUnknownId() throws Exception {
        Customer customer = persist("Acme", null, null, null, null);

        mockMvc.perform(delete("/api/customers/{id}", customer.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.ADMIN)))
                .andExpect(status().isNoContent());

        customerRepository.flush();
        assertThat(customerRepository.findById(customer.getId())).isEmpty();

        mockMvc.perform(delete("/api/customers/{id}", UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.ADMIN)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Customer Not Found"));
    }

    @Test
    void retiredPingPathReturns404() throws Exception {
        mockMvc.perform(get("/api/customers/ping")
                        .header(HttpHeaders.AUTHORIZATION, bearer(Role.USER)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Not Found"));
    }

    private Customer persist(String name, String email, String phone,
                             CustomerStatus status, String notes) {
        return customerRepository.saveAndFlush(Customer.builder()
                .name(name)
                .email(email)
                .phone(phone)
                .status(status)
                .notes(notes)
                .build());
    }

    private String bearer(Role role) {
        String email = role.name().toLowerCase() + "-" + UUID.randomUUID() + "@example.com";
        return "Bearer " + jwtService.generateToken(UUID.randomUUID(), email, role);
    }

    private static String body(String name, String email, String phone, String status, String notes) {
        return """
                {"name":%s,"email":%s,"phone":%s,"status":%s,"notes":%s}
                """.formatted(json(name), json(email), json(phone), json(status), json(notes));
    }

    private static String json(String value) {
        return value == null ? "null" : "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
