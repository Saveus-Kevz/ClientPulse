package com.example.ClientPulse.customer;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CustomerRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void validPayloadHasNoViolations() {
        CustomerRequest request = new CustomerRequest(
                "Acme Corp", "info@acme.com", "+1 (555) 010-0100", CustomerStatus.ACTIVE, "VIP");

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void blankOptionalValuesAreNormalizedAndValid() {
        CustomerRequest request = new CustomerRequest("Acme Corp", "  ", "  ", null, "  ");

        assertThat(request.email()).isNull();
        assertThat(request.phone()).isNull();
        assertThat(request.notes()).isNull();
        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void blankNameIsRejected() {
        CustomerRequest request = new CustomerRequest("  ", null, null, null, null);

        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("name"));
    }

    @Test
    void invalidEmailIsRejected() {
        CustomerRequest request = new CustomerRequest("Acme", "not-an-email", null, null, null);

        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("email"));
    }

    @Test
    void invalidPhoneIsRejected() {
        CustomerRequest request = new CustomerRequest("Acme", null, "call-me", null, null);

        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("phone"));
    }

    @Test
    void overLongValuesAreRejected() {
        CustomerRequest request = new CustomerRequest(
                "x".repeat(121),
                "a".repeat(250) + "@example.com",
                "1".repeat(31),
                null,
                "n".repeat(2001));

        assertThat(validator.validate(request))
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("name", "email", "phone", "notes");
    }
}
