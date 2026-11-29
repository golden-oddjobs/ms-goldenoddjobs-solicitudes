package cl.goldenoddjobs.requests.service;

import cl.goldenoddjobs.requests.events.EventPublisher;
import cl.goldenoddjobs.requests.events.OperationEvent;
import cl.goldenoddjobs.requests.model.AppRequest;
import cl.goldenoddjobs.requests.model.AppRequestStatus;
import cl.goldenoddjobs.requests.repository.AppRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AppRequestServiceTest {

    private AppRequestRepository repository;
    private EventPublisher events;
    private AppRequestService service;

    @BeforeEach
    void setUp() {
        repository = mock(AppRequestRepository.class);
        events = mock(EventPublisher.class);
        service = new AppRequestService(repository, events, new DemoAppPackager());
    }

    private static Jwt jwt(String sub, String group) {
        return Jwt.withTokenValue("token").header("alg", "none").subject(sub)
                .claim("cognito:groups", List.of(group)).claim("username", sub + "@example.com")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
    }

    private static AppRequest request(long id, AppRequestStatus status, String requester, String developer) {
        AppRequest r = new AppRequest();
        r.setId(id);
        r.setTitle("App de turnos");
        r.setAppType("WEB");
        r.setStatus(status);
        r.setRequesterSub(requester);
        r.setDeveloperSub(developer);
        return r;
    }

    private String publishedType() {
        ArgumentCaptor<OperationEvent> captor = ArgumentCaptor.forClass(OperationEvent.class);
        verify(events).publish(captor.capture());
        return captor.getValue().type();
    }

    @Test
    void createPublishesTheRequestAsPublishedForTheCaller() {
        when(repository.save(any(AppRequest.class))).thenAnswer(inv -> {
            AppRequest saved = inv.getArgument(0);
            saved.setId(7L);
            return saved;
        });
        AppRequest incoming = request(99, AppRequestStatus.PAID, "someone-else", "x");

        AppRequest saved = service.create(incoming, jwt("req-1", "SOLICITANTE"));

        assertEquals(7L, saved.getId());
        assertEquals("req-1", saved.getRequesterSub());
        assertEquals(AppRequestStatus.PUBLISHED, saved.getStatus());
        assertNull(saved.getDeveloperSub());
        assertEquals("REQUEST_CREATED", publishedType());
    }

    @Test
    void acceptAssignsTheDeveloperAndPublishesAnEvent() {
        when(repository.accept(eq(5L), eq("dev-1"), any(Instant.class),
                eq(AppRequestStatus.PUBLISHED), eq(AppRequestStatus.ACCEPTED))).thenReturn(1);
        when(repository.findById(5L)).thenReturn(Optional.of(request(5, AppRequestStatus.ACCEPTED, "req-1", "dev-1")));

        AppRequest accepted = service.accept(5L, jwt("dev-1", "DESARROLLADOR"));

        assertEquals(AppRequestStatus.ACCEPTED, accepted.getStatus());
        assertEquals("REQUEST_ACCEPTED", publishedType());
    }

    @Test
    void acceptingARequestSomeoneAlreadyTookIsAConflict() {
        when(repository.accept(any(), any(), any(), any(), any())).thenReturn(0);
        when(repository.findById(5L)).thenReturn(Optional.of(request(5, AppRequestStatus.ACCEPTED, "req-1", "dev-2")));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.accept(5L, jwt("dev-1", "DESARROLLADOR")));

        assertEquals(HttpStatus.CONFLICT, e.getStatusCode());
        verifyNoInteractions(events);
    }

    @Test
    void onlyTheAssignedDeveloperCanDeliver() {
        when(repository.deliver(any(), any(), any(), any(), any())).thenReturn(0);
        when(repository.findById(5L)).thenReturn(Optional.of(request(5, AppRequestStatus.ACCEPTED, "req-1", "dev-2")));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.deliver(5L, jwt("dev-1", "DESARROLLADOR")));

        assertEquals(HttpStatus.FORBIDDEN, e.getStatusCode());
    }

    @Test
    void deliverMovesAnAcceptedRequestToDelivered() {
        when(repository.deliver(eq(5L), eq("dev-1"), any(Instant.class),
                eq(AppRequestStatus.ACCEPTED), eq(AppRequestStatus.DELIVERED))).thenReturn(1);
        when(repository.findById(5L)).thenReturn(Optional.of(request(5, AppRequestStatus.DELIVERED, "req-1", "dev-1")));

        assertEquals(AppRequestStatus.DELIVERED, service.deliver(5L, jwt("dev-1", "DESARROLLADOR")).getStatus());
        assertEquals("REQUEST_DELIVERED", publishedType());
    }

    @Test
    void someoneElsesRequestLooksLikeItDoesNotExist() {
        when(repository.findById(5L)).thenReturn(Optional.of(request(5, AppRequestStatus.PAID, "req-1", "dev-1")));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.findForRequester(5L, jwt("req-2", "SOLICITANTE")));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatusCode());
    }

    @Test
    void downloadIsLockedUntilTheRequestIsPaid() {
        when(repository.findById(5L)).thenReturn(Optional.of(request(5, AppRequestStatus.DELIVERED, "req-1", "dev-1")));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.download(5L, jwt("req-1", "SOLICITANTE")));

        assertEquals(HttpStatus.PAYMENT_REQUIRED, e.getStatusCode());
        verifyNoInteractions(events);
    }

    @Test
    void paidRequestDownloadsAZipWithTheApp() throws Exception {
        when(repository.findById(5L)).thenReturn(Optional.of(request(5, AppRequestStatus.PAID, "req-1", "dev-1")));

        AppRequestService.Download download = service.download(5L, jwt("req-1", "SOLICITANTE"));

        assertEquals("golden-oddjobs-solicitud-5.zip", download.fileName());
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(download.content()), StandardCharsets.UTF_8)) {
            ZipEntry first = zip.getNextEntry();
            assertNotNull(first);
            assertEquals("README.md", first.getName());
            assertTrue(new String(zip.readAllBytes(), StandardCharsets.UTF_8).contains("App de turnos"));
        }
        assertEquals("REQUEST_DOWNLOADED", publishedType());
    }
}
