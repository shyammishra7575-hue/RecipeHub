package com.recipehub.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordHashingTest {
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(11);

    @Test
    void hashesAreSaltedAndVerifiable() {
        String a = encoder.encode("S3cret!pass");
        String b = encoder.encode("S3cret!pass");
        assertThat(a).isNotEqualTo(b).startsWith("$2a$11$").doesNotContain("S3cret");
        assertThat(encoder.matches("S3cret!pass", a)).isTrue();
        assertThat(encoder.matches("s3cret!pass", a)).isFalse();
    }
}
