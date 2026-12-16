package com.example.ClientPulse.customer;

import com.example.ClientPulse.common.CustomerNotFoundException;
import com.example.ClientPulse.common.DuplicateCustomerEmailException;
import com.example.ClientPulse.common.InvalidCustomerQueryException;
import com.example.ClientPulse.common.PageResponse;
import com.example.ClientPulse.security.AuthenticatedUser;
import com.example.ClientPulse.user.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CustomerServiceTest {

    @Autowired
    private CustomerService customerService;

    @Autowired
    private CustomerRepository customerRepository;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createDefaultsStatusAndNormalizesFields() {
        CustomerResponse response = customerService.create(new CustomerRequest(
                "  Acme Corp  ", "  INFO@ACME.COM ", "  +1 (555) 010-0100  ", null, "  VIP  "));

        assertThat(response.id()).isNotNull();
        assertThat(response.name()).isEqualTo("Acme Corp");
        assertThat(response.email()).isEqualTo("info@acme.com");
        assertThat(response.phone()).isEqualTo("+1 (555) 010-0100");
        assertThat(response.status()).isEqualTo(CustomerStatus.LEAD);
        assertThat(response.notes()).isEqualTo("VIP");
        assertThat(response.createdAt()).isNotNull();
        assertThat(response.updatedAt()).isNotNull();
    }

    @Test
    void createStoresBlankOptionalFieldsAsNull() {
        CustomerResponse response = customerService.create(new CustomerRequest(
                "Beta LLC", "  ", "  ", null, "  "));

        assertThat(response.email()).isNull();
        assertThat(response.phone()).isNull();
        assertThat(response.notes()).isNull();
    }

    @Test
    void createRejectsDuplicateEmailIgnoringCase() {
        customerService.create(new CustomerRequest("First", "dup@example.com", null, null, null));

        assertThatThrownBy(() -> customerService.create(
                new CustomerRequest("Second", "DUP@example.com", null, null, null)))
                .isInstanceOf(DuplicateCustomerEmailException.class);
    }

    @Test
    void updateReplacesFieldsAndClearsOmittedOptionals() {
        CustomerResponse created = customerService.create(new CustomerRequest(
                "Acme", "info@acme.com", "+1 555", CustomerStatus.ACTIVE, "VIP"));

        CustomerResponse updated = customerService.update(created.id(),
                new CustomerRequest("Acme Updated", null, null, null, null));

        assertThat(updated.name()).isEqualTo("Acme Updated");
        assertThat(updated.email()).isNull();
        assertThat(updated.phone()).isNull();
        assertThat(updated.notes()).isNull();
        assertThat(updated.status()).isEqualTo(CustomerStatus.ACTIVE);
        assertThat(updated.createdAt()).isEqualTo(created.createdAt());
        assertThat(updated.updatedAt()).isAfterOrEqualTo(created.updatedAt());
    }

    @Test
    void updateAllowsSameEmailAndKeepsStatusWhenOmitted() {
        CustomerResponse created = customerService.create(new CustomerRequest(
                "Acme", "info@acme.com", null, CustomerStatus.ACTIVE, null));

        CustomerResponse updated = customerService.update(created.id(),
                new CustomerRequest("Acme", "INFO@ACME.COM", null, null, null));

        assertThat(updated.email()).isEqualTo("info@acme.com");
        assertThat(updated.status()).isEqualTo(CustomerStatus.ACTIVE);
    }

    @Test
    void updateRejectsEmailUsedByAnotherCustomer() {
        customerService.create(new CustomerRequest("First", "first@example.com", null, null, null));
        CustomerResponse second = customerService.create(
                new CustomerRequest("Second", "second@example.com", null, null, null));

        assertThatThrownBy(() -> customerService.update(second.id(),
                new CustomerRequest("Second", "FIRST@example.com", null, null, null)))
                .isInstanceOf(DuplicateCustomerEmailException.class);
    }

    @Test
    void getAndUpdateUnknownIdThrowNotFound() {
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> customerService.get(unknown))
                .isInstanceOf(CustomerNotFoundException.class);
        assertThatThrownBy(() -> customerService.update(unknown,
                new CustomerRequest("Acme", null, null, null, null)))
                .isInstanceOf(CustomerNotFoundException.class);
    }

    @Test
    void deleteAsAdminRemovesCustomer() {
        CustomerResponse created = customerService.create(
                new CustomerRequest("Acme", null, null, null, null));
        authenticate(Role.ADMIN);

        customerService.delete(created.id());
        customerRepository.flush();

        assertThat(customerRepository.findById(created.id())).isEmpty();
    }

    @Test
    void deleteUnknownIdAsAdminThrowsNotFound() {
        authenticate(Role.ADMIN);

        assertThatThrownBy(() -> customerService.delete(UUID.randomUUID()))
                .isInstanceOf(CustomerNotFoundException.class);
    }

    @Test
    void listClampsPageSizeAndMapsPageMetadata() {
        for (int i = 1; i <= 3; i++) {
            customerService.create(new CustomerRequest("Customer " + i, null, null, null, null));
        }

        PageResponse<CustomerResponse> response = customerService.list(null, null,
                PageRequest.of(0, 500, Sort.by("name")));

        assertThat(response.size()).isEqualTo(100);
        assertThat(response.page()).isZero();
        assertThat(response.content()).hasSize(3);
        assertThat(response.totalElements()).isEqualTo(3);
        assertThat(response.totalPages()).isEqualTo(1);
    }

    @Test
    void listRejectsUnsupportedSortField() {
        assertThatThrownBy(() -> customerService.list(null, null,
                PageRequest.of(0, 15, Sort.by("passwordHash"))))
                .isInstanceOf(InvalidCustomerQueryException.class);
    }

    @Test
    void listEscapesWildcardsAndSearchesCaseInsensitively() {
        CustomerResponse percent = customerService.create(
                new CustomerRequest("100% Real", null, null, null, null));
        customerService.create(new CustomerRequest("100X Real", null, null, null, null));
        CustomerResponse acme = customerService.create(
                new CustomerRequest("Acme Corp", "info@acme.com", null, null, null));

        PageResponse<CustomerResponse> wildcard = customerService.list("%", null,
                PageRequest.of(0, 15, Sort.by("name")));
        PageResponse<CustomerResponse> search = customerService.list("  ACME  ", null,
                PageRequest.of(0, 15, Sort.by("name")));

        assertThat(wildcard.content()).extracting(CustomerResponse::id)
                .containsExactly(percent.id());
        assertThat(search.content()).extracting(CustomerResponse::id)
                .containsExactly(acme.id());
    }

    @Test
    void listFiltersByStatus() {
        customerService.create(new CustomerRequest("Lead Co", null, null, CustomerStatus.LEAD, null));
        CustomerResponse active = customerService.create(
                new CustomerRequest("Active Co", null, null, CustomerStatus.ACTIVE, null));

        PageResponse<CustomerResponse> response = customerService.list(null, CustomerStatus.ACTIVE,
                PageRequest.of(0, 15, Sort.by("name")));

        assertThat(response.content()).extracting(CustomerResponse::id)
                .containsExactly(active.id());
    }

    @Test
    void listReturnsEmptyPageWhenNothingMatches() {
        PageResponse<CustomerResponse> response = customerService.list("missing", null,
                PageRequest.of(0, 15, Sort.by("name")));

        assertThat(response.content()).isEmpty();
        assertThat(response.totalElements()).isZero();
        assertThat(response.totalPages()).isZero();
    }

    private static void authenticate(Role role) {
        AuthenticatedUser principal = new AuthenticatedUser(
                UUID.randomUUID(), "admin@example.com", role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        principal, null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + role.name()))));
    }
}
