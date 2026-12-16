package com.example.ClientPulse.customer;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@ActiveProfiles("test")
class CustomerRepositoryTest {

    @Autowired
    private CustomerRepository customerRepository;

    @Test
    void savesAndReloadsCustomerWithNormalizedFields() {
        Customer saved = customerRepository.saveAndFlush(Customer.builder()
                .name("  Acme Corp  ")
                .email("  Info@Acme.COM ")
                .phone("  +1 (555) 010-0100  ")
                .status(CustomerStatus.ACTIVE)
                .notes("  VIP  ")
                .build());

        Customer reloaded = customerRepository.findById(saved.getId()).orElseThrow();

        assertThat(reloaded.getId()).isNotNull();
        assertThat(reloaded.getName()).isEqualTo("Acme Corp");
        assertThat(reloaded.getEmail()).isEqualTo("info@acme.com");
        assertThat(reloaded.getPhone()).isEqualTo("+1 (555) 010-0100");
        assertThat(reloaded.getStatus()).isEqualTo(CustomerStatus.ACTIVE);
        assertThat(reloaded.getNotes()).isEqualTo("VIP");
        assertThat(reloaded.getCreatedAt()).isNotNull();
        assertThat(reloaded.getUpdatedAt()).isNotNull();
    }

    @Test
    void blankOptionalValuesAreStoredAsNull() {
        Customer saved = customerRepository.saveAndFlush(Customer.builder()
                .name("Beta LLC")
                .email("   ")
                .phone(" ")
                .notes("  ")
                .build());

        Customer reloaded = customerRepository.findById(saved.getId()).orElseThrow();

        assertThat(reloaded.getEmail()).isNull();
        assertThat(reloaded.getPhone()).isNull();
        assertThat(reloaded.getNotes()).isNull();
        assertThat(reloaded.getStatus()).isEqualTo(CustomerStatus.LEAD);
    }

    @Test
    void duplicateEmailViolatesUniqueConstraintIgnoringCase() {
        customerRepository.saveAndFlush(Customer.builder()
                .name("First")
                .email("duplicate@example.com")
                .build());

        assertThatThrownBy(() -> customerRepository.saveAndFlush(Customer.builder()
                .name("Second")
                .email("DUPLICATE@example.com")
                .build()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void searchesNameEmailAndPhoneSubstringsIgnoringCase() {
        Customer acme = customerRepository.saveAndFlush(Customer.builder()
                .name("Acme Corp")
                .email("info@acme.com")
                .phone("+1 555 0100")
                .build());
        Customer beta = customerRepository.saveAndFlush(Customer.builder()
                .name("Beta LLC")
                .email("hello@beta.io")
                .phone("+1 444 0200")
                .build());

        assertThat(customerRepository.search("acme", null, PageRequest.of(0, 15, Sort.by("name")))
                .getContent()).extracting(Customer::getId).containsExactly(acme.getId());
        assertThat(customerRepository.search("INFO@", null, PageRequest.of(0, 15, Sort.by("name")))
                .getContent()).extracting(Customer::getId).containsExactly(acme.getId());
        assertThat(customerRepository.search("555", null, PageRequest.of(0, 15, Sort.by("name")))
                .getContent()).extracting(Customer::getId).containsExactly(acme.getId());
        assertThat(customerRepository.search("beta", null, PageRequest.of(0, 15, Sort.by("name")))
                .getContent()).extracting(Customer::getId).containsExactly(beta.getId());
    }

    @Test
    void filtersByStatus() {
        customerRepository.saveAndFlush(Customer.builder()
                .name("Lead Co")
                .status(CustomerStatus.LEAD)
                .build());
        Customer active = customerRepository.saveAndFlush(Customer.builder()
                .name("Active Co")
                .status(CustomerStatus.ACTIVE)
                .build());

        Page<Customer> page = customerRepository.search(null, CustomerStatus.ACTIVE,
                PageRequest.of(0, 15, Sort.by("name")));

        assertThat(page.getContent()).extracting(Customer::getId).containsExactly(active.getId());
    }

    @Test
    void pagesResults() {
        for (int i = 1; i <= 20; i++) {
            customerRepository.save(Customer.builder()
                    .name("Customer %02d".formatted(i))
                    .build());
        }
        customerRepository.flush();

        Page<Customer> first = customerRepository.search(null, null,
                PageRequest.of(0, 15, Sort.by("name")));
        Page<Customer> second = customerRepository.search(null, null,
                PageRequest.of(1, 15, Sort.by("name")));

        assertThat(first.getContent()).hasSize(15);
        assertThat(first.getTotalElements()).isEqualTo(20);
        assertThat(first.getTotalPages()).isEqualTo(2);
        assertThat(second.getContent()).hasSize(5);
    }

    @Test
    void searchTreatsEscapedWildcardsLiterally() {
        Customer percent = customerRepository.saveAndFlush(Customer.builder()
                .name("100% Real")
                .build());
        customerRepository.saveAndFlush(Customer.builder()
                .name("100X Real")
                .build());

        // The service escapes "%" as "!%"; the repository query uses "!" as the escape character.
        Page<Customer> page = customerRepository.search("!%", null,
                PageRequest.of(0, 15, Sort.by("name")));

        assertThat(page.getContent()).extracting(Customer::getId).containsExactly(percent.getId());
    }
}
