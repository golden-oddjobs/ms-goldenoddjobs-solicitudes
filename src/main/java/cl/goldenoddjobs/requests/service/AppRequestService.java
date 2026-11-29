package cl.goldenoddjobs.requests.service;

import cl.goldenoddjobs.requests.events.EventPublisher;
import cl.goldenoddjobs.requests.events.OperationEvent;
import cl.goldenoddjobs.requests.model.AppRequest;
import cl.goldenoddjobs.requests.model.AppRequestStatus;
import cl.goldenoddjobs.requests.repository.AppRequestRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

import static cl.goldenoddjobs.requests.events.OperationEvent.data;

/**
 * Request lifecycle: PUBLICADA -> ACEPTADA -> ENTREGADA -> PAGADA.
 * PAGADA is set by the golden-unlock Lambda after an approved payment; this service only
 * lets the requester download the app once the request is paid.
 */
@Service
public class AppRequestService {

    private static final String ENTITY = "request";

    private final AppRequestRepository repository;
    private final EventPublisher events;
    private final DemoAppPackager packager;

    public AppRequestService(AppRequestRepository repository, EventPublisher events, DemoAppPackager packager) {
        this.repository = repository;
        this.events = events;
        this.packager = packager;
    }

    public record Download(String fileName, byte[] content) {
    }

    public AppRequest create(AppRequest request, Jwt jwt) {
        request.setId(null);
        request.setRequesterSub(jwt.getSubject());
        request.setDeveloperSub(null);
        request.setStatus(AppRequestStatus.PUBLISHED);
        request.setCreatedAt(Instant.now());
        request.setAcceptedAt(null);
        request.setDeliveredAt(null);
        request.setPaidAt(null);
        AppRequest saved = repository.save(request);
        events.publish(OperationEvent.of("REQUEST_CREATED", jwt, ENTITY, saved.getId(),
                data("titulo", saved.getTitle(), "tipoApp", saved.getAppType())));
        return saved;
    }

    public List<AppRequest> listAvailable() {
        return repository.findByStatus(AppRequestStatus.PUBLISHED);
    }

    public List<AppRequest> listMine(Jwt jwt) {
        return repository.findByRequesterSubOrderByCreatedAtDesc(jwt.getSubject());
    }

    public List<AppRequest> listAssigned(Jwt jwt) {
        return repository.findByDeveloperSubOrderByCreatedAtDesc(jwt.getSubject());
    }

    public List<AppRequest> listAll() {
        return repository.findAll();
    }

    public AppRequest accept(Long id, Jwt jwt) {
        int updated = repository.accept(id, jwt.getSubject(), Instant.now(),
                AppRequestStatus.PUBLISHED, AppRequestStatus.ACCEPTED);
        AppRequest current = find(id);
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La solicitud ya no está disponible (estado " + current.getStatus().getValue() + ")");
        }
        events.publish(OperationEvent.of("REQUEST_ACCEPTED", jwt, ENTITY, id, data("titulo", current.getTitle())));
        return current;
    }

    public AppRequest deliver(Long id, Jwt jwt) {
        int updated = repository.deliver(id, jwt.getSubject(), Instant.now(),
                AppRequestStatus.ACCEPTED, AppRequestStatus.DELIVERED);
        AppRequest current = find(id);
        if (updated == 0) {
            if (!jwt.getSubject().equals(current.getDeveloperSub())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Solo el desarrollador que aceptó la solicitud puede entregarla");
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Solo se puede entregar una solicitud ACEPTADA (estado " + current.getStatus().getValue() + ")");
        }
        events.publish(OperationEvent.of("REQUEST_DELIVERED", jwt, ENTITY, id, data("titulo", current.getTitle())));
        return current;
    }

    /** A request as seen by its requester. Someone else's request answers 404, not 403, to hide that it exists. */
    public AppRequest findForRequester(Long id, Jwt jwt) {
        AppRequest request = find(id);
        if (!jwt.getSubject().equals(request.getRequesterSub())) {
            throw notFound(id);
        }
        return request;
    }

    public Download download(Long id, Jwt jwt) {
        AppRequest request = findForRequester(id, jwt);
        if (request.getStatus() != AppRequestStatus.PAID) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                    "Debes pagar la solicitud para descargar la app");
        }
        Download download = new Download(packager.fileName(request), packager.build(request));
        events.publish(OperationEvent.of("REQUEST_DOWNLOADED", jwt, ENTITY, id, data("titulo", request.getTitle())));
        return download;
    }

    private AppRequest find(Long id) {
        return repository.findById(id).orElseThrow(() -> notFound(id));
    }

    private static ResponseStatusException notFound(Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Solicitud " + id + " no encontrada");
    }
}
