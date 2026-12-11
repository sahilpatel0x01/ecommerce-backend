package com.sahil.ecommerce;

import com.sahil.ecommerce.security.JwtService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    // 256-bit Base64 secret used only for this unit test.
    private final JwtService jwtService = new JwtService(
            "dGVzdF9zZWNyZXRfa2V5X2Zvcl9lY29tbWVyY2VfYmFja2VuZF90ZXN0cw==",
            3_600_000L);

    @Test
    void generatesAndParsesToken() {
        String token = jwtService.generateToken("alice@example.com", "CUSTOMER");

        assertThat(token).isNotBlank();
        assertThat(jwtService.extractEmail(token)).isEqualTo("alice@example.com");
        assertThat(jwtService.isTokenValid(token, "alice@example.com")).isTrue();
    }

    @Test
    void rejectsTokenForWrongUser() {
        String token = jwtService.generateToken("alice@example.com", "CUSTOMER");
        assertThat(jwtService.isTokenValid(token, "bob@example.com")).isFalse();
    }

    @Test
    void rejectsGarbageToken() {
        assertThat(jwtService.isTokenValid("not-a-real-token", "alice@example.com")).isFalse();
    }
}
