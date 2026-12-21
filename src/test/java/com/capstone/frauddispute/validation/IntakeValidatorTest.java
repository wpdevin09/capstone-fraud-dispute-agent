package com.capstone.frauddispute.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class IntakeValidatorTest {

    private final PiiGuard guard = new PiiGuard();

    @Test
    void detectsEmailCardAndPhone() {
        assertThat(guard.containsPii("write to john.doe@example.com")).isTrue();
        assertThat(guard.containsPii("card 4111 1111 1111 1111 was used")).isTrue();
        assertThat(guard.containsPii("call +1 415 555 0123")).isTrue();
        assertThat(guard.containsPii("I do not recognise TXN-801 for 249.90 USD")).isFalse();
    }

    @Test
    void redactsPii() {
        assertThat(guard.redact("mail a@b.io now")).isEqualTo("mail [email] now");
    }

    @Test
    void maskedReferencePattern() {
        assertThat(IntakeValidator.MASKED_REF.matcher("CUST-9F2A").matches()).isTrue();
        assertThat(IntakeValidator.MASKED_REF.matcher("MRC-STREAM-14").matches()).isTrue();
        assertThat(IntakeValidator.MASKED_REF.matcher("John Smith").matches()).isFalse();
        assertThatThrownBy(() -> {
            throw new ValidationException("x", java.util.List.of("a"));
        }).isInstanceOf(ValidationException.class);
    }
}
