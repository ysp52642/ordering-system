package com.ordering;

import static org.assertj.core.api.Assertions.assertThat;

import com.ordering.model.OptionChoice;
import com.ordering.model.OptionGroup;
import com.ordering.security.JwtService;
import com.ordering.util.JsonbMapper;
import io.jsonwebtoken.Claims;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PGobject;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

class OrderingCoreTests {

    @Test
    void jsonbMapperShouldRoundTripOptionGroupsThroughPgObject() {
        JsonbMapper mapper = new JsonbMapper(JsonMapper.builder().build());
        List<OptionGroup> source = List.of(
                new OptionGroup(
                        "spice",
                        "辣度",
                        "SINGLE",
                        true,
                        List.of(new OptionChoice("mild", "微辣", new BigDecimal("0.00")))
                )
        );

        PGobject pgObject = mapper.toPgJsonb(source);
        assertThat(pgObject.getType()).isEqualTo("jsonb");
        assertThat(pgObject.getValue()).contains("spice");

        List<OptionGroup> restored = mapper.fromPgJsonb(
                pgObject,
                new TypeReference<List<OptionGroup>>() {},
                List.of()
        );
        assertThat(restored).hasSize(1);
        assertThat(restored.getFirst().name()).isEqualTo("辣度");
        assertThat(restored.getFirst().choices().getFirst().choiceId()).isEqualTo("mild");
    }

    @Test
    void jwtServiceShouldGenerateAndParseAdminToken() {
        JwtService jwtService = new JwtService(
                "OrderingSystemTestSecretKeyForUnitTests2026MustBeLongEnough!",
                3600000L
        );
        String token = jwtService.generateToken(1L, "admin", "ADMIN");
        assertThat(jwtService.isValid(token)).isTrue();

        Claims claims = jwtService.parseClaims(token);
        assertThat(claims.getSubject()).isEqualTo("admin");
        assertThat(claims.get("role", String.class)).isEqualTo("ADMIN");
    }

    @Test
    void seedAdminPasswordHashShouldMatchAdmin123() {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        String seedHash = "$2a$10$kOC1qER4aA1s/7.zZHAR1Of0X/aKnid3XzTnZZX6HasMg/xEEGyk6";
        assertThat(encoder.matches("admin123", seedHash)).isTrue();
    }
}
