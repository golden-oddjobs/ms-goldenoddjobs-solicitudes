package cl.goldenoddjobs.requests.controller;

import cl.goldenoddjobs.requests.model.AppRequest;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.jwt.Jwt;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class AppRequestControllerSecurityTest {

    private String ruleOf(String name, Class<?>... parameterTypes) throws NoSuchMethodException {
        Method method = AppRequestController.class.getMethod(name, parameterTypes);
        PreAuthorize rule = method.getAnnotation(PreAuthorize.class);
        assertNotNull(rule, name + " must be protected with @PreAuthorize");
        return rule.value();
    }

    @Test
    void requesterEndpointsAreOnlyForSolicitante() throws Exception {
        assertEquals("hasRole('SOLICITANTE')", ruleOf("createRequest", AppRequest.class, Jwt.class));
        assertEquals("hasRole('SOLICITANTE')", ruleOf("listMine", Jwt.class));
        assertEquals("hasRole('SOLICITANTE')", ruleOf("getMine", Long.class, Jwt.class));
        assertEquals("hasRole('SOLICITANTE')", ruleOf("download", Long.class, Jwt.class));
    }

    @Test
    void developerEndpointsAreOnlyForDesarrollador() throws Exception {
        assertEquals("hasRole('DESARROLLADOR')", ruleOf("listAvailable"));
        assertEquals("hasRole('DESARROLLADOR')", ruleOf("listAssigned", Jwt.class));
        assertEquals("hasRole('DESARROLLADOR')", ruleOf("accept", Long.class, Jwt.class));
        assertEquals("hasRole('DESARROLLADOR')", ruleOf("deliver", Long.class, Jwt.class));
    }

    @Test
    void onlyAdminsCanListEveryRequest() throws Exception {
        assertEquals("hasRole('ADMIN')", ruleOf("listAll"));
    }
}
