package com.example.ClientPulse.customer;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, UUID id);

    /**
     * Searches name, email, and phone with one optional term, plus an optional
     * exact status. The term is expected to be pre-escaped with {@code !} as
     * the escape character.
     */
    @Query("""
            select c from Customer c
            where (cast(:status as string) is null or c.status = :status)
              and (cast(:q as string) is null or
                   lower(c.name) like lower(cast(concat('%', :q, '%') as string)) escape '!' or
                   lower(c.email) like lower(cast(concat('%', :q, '%') as string)) escape '!' or
                   lower(c.phone) like lower(cast(concat('%', :q, '%') as string)) escape '!')
            """)
    Page<Customer> search(@Param("q") String q,
                          @Param("status") CustomerStatus status,
                          Pageable pageable);
}
