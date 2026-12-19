package com.example.ClientPulse.customer;

import com.example.ClientPulse.common.CustomerNotFoundException;
import com.example.ClientPulse.common.DuplicateCustomerEmailException;
import com.example.ClientPulse.common.InvalidCustomerQueryException;
import com.example.ClientPulse.common.PageResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class CustomerService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> SORTABLE_FIELDS =
            Set.of("name", "email", "phone", "status", "createdAt", "updatedAt");
    private static final String DUPLICATE_EMAIL = "A customer with this email already exists";

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Transactional
    public CustomerResponse create(CustomerRequest request) {
        String email = normalizeEmail(request.email());
        if (email != null && customerRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateCustomerEmailException(DUPLICATE_EMAIL);
        }

        Customer customer = Customer.builder()
                .name(request.name())
                .email(email)
                .phone(request.phone())
                .status(request.status())
                .notes(request.notes())
                .build();

        try {
            customer = customerRepository.saveAndFlush(customer);
        } catch (DataIntegrityViolationException exception) {
            // A concurrent create can slip past the exists check; the unique
            // constraint is the source of truth.
            throw new DuplicateCustomerEmailException(DUPLICATE_EMAIL);
        }

        return toResponse(customer);
    }

    @Transactional(readOnly = true)
    public CustomerResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> list(String q, CustomerStatus status, Pageable pageable) {
        Pageable effective = sanitize(pageable);
        Page<CustomerResponse> page = customerRepository
                .search(normalizeQuery(q), status, effective)
                .map(this::toResponse);
        return PageResponse.from(page);
    }

    @Transactional
    public CustomerResponse update(UUID id, CustomerRequest request) {
        Customer customer = find(id);
        String email = normalizeEmail(request.email());
        if (email != null && customerRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new DuplicateCustomerEmailException(DUPLICATE_EMAIL);
        }

        customer.setName(request.name());
        customer.setEmail(email);
        customer.setPhone(request.phone());
        customer.setNotes(request.notes());
        if (request.status() != null) {
            customer.setStatus(request.status());
        }
        // Ensure the row is dirty even when every submitted value is unchanged,
        // so @PreUpdate refreshes updatedAt.
        customer.setUpdatedAt(Instant.now());

        try {
            customer = customerRepository.saveAndFlush(customer);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateCustomerEmailException(DUPLICATE_EMAIL);
        }

        return toResponse(customer);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(UUID id) {
        customerRepository.delete(find(id));
    }

    private Customer find(UUID id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new CustomerNotFoundException(id));
    }

    private CustomerResponse toResponse(Customer customer) {
        return new CustomerResponse(
                customer.getId(),
                customer.getName(),
                customer.getEmail(),
                customer.getPhone(),
                customer.getStatus(),
                customer.getNotes(),
                customer.getCreatedAt(),
                customer.getUpdatedAt());
    }

    private static Pageable sanitize(Pageable pageable) {
        if (pageable.isUnpaged()) {
            return PageRequest.of(0, 15, Sort.by(Sort.Direction.ASC, "name"));
        }

        int page = Math.max(0, pageable.getPageNumber());
        int size = Math.max(1, Math.min(pageable.getPageSize(), MAX_PAGE_SIZE));
        return PageRequest.of(page, size, sanitizeSort(pageable.getSort()));
    }

    private static Sort sanitizeSort(Sort sort) {
        if (sort.isUnsorted()) {
            return Sort.by(Sort.Direction.ASC, "name");
        }

        List<Sort.Order> orders = sort.stream()
                .map(order -> {
                    if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                        throw new InvalidCustomerQueryException(
                                "Unsupported sort field: " + order.getProperty());
                    }
                    return order;
                })
                .toList();
        return Sort.by(orders);
    }

    private static String normalizeQuery(String q) {
        if (q == null) {
            return null;
        }
        String trimmed = q.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    private static String normalizeEmail(String email) {
        if (email == null) {
            return null;
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        return normalized.isEmpty() ? null : normalized;
    }
}
