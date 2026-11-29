package cl.goldenoddjobs.requests.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "solicitud")
public class AppRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonProperty("titulo")
    @Column(name = "titulo")
    private String title;

    @JsonProperty("descripcion")
    @Column(name = "descripcion", length = 2000)
    private String description;

    @JsonProperty("tipoApp")
    @Column(name = "tipo_app")
    private String appType; // MOVIL, WEB, ESCRITORIO

    @JsonProperty("solicitanteSub")
    @Column(name = "solicitante_sub")
    private String requesterSub;

    @JsonProperty("desarrolladorSub")
    @Column(name = "desarrollador_sub")
    private String developerSub;

    @JsonProperty("estado")
    @Convert(converter = AppRequestStatusConverter.class)
    @Column(name = "estado")
    private AppRequestStatus status;

    @JsonProperty("creadaEn")
    @Column(name = "creada_en")
    private Instant createdAt;

    @JsonProperty("aceptadaEn")
    @Column(name = "aceptada_en")
    private Instant acceptedAt;

    @JsonProperty("entregadaEn")
    @Column(name = "entregada_en")
    private Instant deliveredAt;

    @JsonProperty("pagadaEn")
    @Column(name = "pagada_en")
    private Instant paidAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getAppType() { return appType; }
    public void setAppType(String appType) { this.appType = appType; }
    public String getRequesterSub() { return requesterSub; }
    public void setRequesterSub(String requesterSub) { this.requesterSub = requesterSub; }
    public String getDeveloperSub() { return developerSub; }
    public void setDeveloperSub(String developerSub) { this.developerSub = developerSub; }
    public AppRequestStatus getStatus() { return status; }
    public void setStatus(AppRequestStatus status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getAcceptedAt() { return acceptedAt; }
    public void setAcceptedAt(Instant acceptedAt) { this.acceptedAt = acceptedAt; }
    public Instant getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(Instant deliveredAt) { this.deliveredAt = deliveredAt; }
    public Instant getPaidAt() { return paidAt; }
    public void setPaidAt(Instant paidAt) { this.paidAt = paidAt; }
}
