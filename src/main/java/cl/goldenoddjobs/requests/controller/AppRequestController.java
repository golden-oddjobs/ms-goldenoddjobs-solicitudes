package cl.goldenoddjobs.requests.controller;

import cl.goldenoddjobs.requests.model.AppRequest;
import cl.goldenoddjobs.requests.service.AppRequestService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class AppRequestController {

    private final AppRequestService service;

    public AppRequestController(AppRequestService service) {
        this.service = service;
    }

    // ---- Requester (SOLICITANTE) ----

    @PostMapping("/solicitudes")
    @PreAuthorize("hasRole('SOLICITANTE')")
    public ResponseEntity<AppRequest> createRequest(@RequestBody AppRequest appRequest,
                                                    @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(service.create(appRequest, jwt));
    }

    @GetMapping("/solicitudes/mias")
    @PreAuthorize("hasRole('SOLICITANTE')")
    public ResponseEntity<List<AppRequest>> listMine(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(service.listMine(jwt));
    }

    /** Also used by ms-payments (forwarding the user's token) to check owner and status before charging. */
    @GetMapping("/solicitudes/{id}")
    @PreAuthorize("hasRole('SOLICITANTE')")
    public ResponseEntity<AppRequest> getMine(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(service.findForRequester(id, jwt));
    }

    @GetMapping("/solicitudes/{id}/descarga")
    @PreAuthorize("hasRole('SOLICITANTE')")
    public ResponseEntity<byte[]> download(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        AppRequestService.Download download = service.download(id, jwt);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(download.fileName()).build().toString())
                .contentType(MediaType.parseMediaType("application/zip"))
                .body(download.content());
    }

    // ---- Developer (DESARROLLADOR) ----

    @GetMapping("/solicitudes/disponibles")
    @PreAuthorize("hasRole('DESARROLLADOR')")
    public ResponseEntity<List<AppRequest>> listAvailable() {
        return ResponseEntity.ok(service.listAvailable());
    }

    @GetMapping("/solicitudes/asignadas")
    @PreAuthorize("hasRole('DESARROLLADOR')")
    public ResponseEntity<List<AppRequest>> listAssigned(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(service.listAssigned(jwt));
    }

    @PostMapping("/solicitudes/{id}/aceptar")
    @PreAuthorize("hasRole('DESARROLLADOR')")
    public ResponseEntity<AppRequest> accept(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(service.accept(id, jwt));
    }

    @PostMapping("/solicitudes/{id}/entregar")
    @PreAuthorize("hasRole('DESARROLLADOR')")
    public ResponseEntity<AppRequest> deliver(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(service.deliver(id, jwt));
    }

    // ---- Admin ----

    @GetMapping("/admin/solicitudes")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<AppRequest>> listAll() {
        return ResponseEntity.ok(service.listAll());
    }
}
