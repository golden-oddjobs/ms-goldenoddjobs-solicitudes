package cl.goldenoddjobs.requests.events;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class OperationEventTest {

    private final ObjectMapper mapper = new ObjectMapper()
            .findAndRegisterModules()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Test
    void serializesWithTheContractTheConsumersExpect() throws Exception {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject("sub-1")
                .claim("cognito:groups", List.of("SOLICITANTE")).claim("username", "ana@example.com")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();

        OperationEvent event = OperationEvent.of("REQUEST_CREATED", jwt, "request", 42L,
                OperationEvent.data("titulo", "App", "descripcion", null));
        JsonNode json = mapper.readTree(mapper.writeValueAsString(event));

        assertFalse(json.get("eventId").asText().isBlank());
        assertEquals("REQUEST_CREATED", json.get("type").asText());
        assertTrue(json.get("occurredAt").isTextual(), "occurredAt must be an ISO string");
        assertEquals("ana@example.com", json.get("actor").get("email").asText());
        assertEquals("SOLICITANTE", json.get("actor").get("role").asText());
        assertEquals("42", json.get("entity").get("id").asText());
        assertEquals(Map.of("titulo", "App"), mapper.convertValue(json.get("data"), Map.class));
    }
}
