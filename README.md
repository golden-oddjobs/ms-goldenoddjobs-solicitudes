# ms-goldenoddjobs-solicitudes

Microservicio del **ciclo de vida de una solicitud** en Golden-Oddjobs: publicar, aceptar, entregar y descargar. Cada operación se registra en la auditoría.

> Documentación del sistema completo (contexto, requerimientos, HU, flujos y C2) en [`ms-goldenoddjobs-bff/docs`](https://github.com/golden-oddjobs/ms-goldenoddjobs-bff/tree/main/docs).

**Stack:** Java 21, Spring Boot 3.3, Spring Security (OAuth2 Resource Server), Spring Data JPA, spring-kafka, Supabase PostgreSQL · **Corre en:** EC2 apps, puerto `8081`.

## C3: componentes

```mermaid
flowchart TB
    GW["API Gateway"] --> F
    PAY["ms-payments<br/>(IP privada)"] --> F

    subgraph SOL["ms-goldenoddjobs-solicitudes · Spring Boot 3"]
        F["ApiSecretFilter<br/><i>[Filtro]</i><br/>401 sin x-api-secret"]
        SEC["SecurityConfig<br/><i>[Config]</i><br/>JWT Cognito → ROLE_* · reglas por URL"]
        C["AppRequestController<br/><i>[REST]</i><br/>@PreAuthorize por rol"]
        S["AppRequestService<br/><i>[Servicio]</i><br/>reglas de negocio y estados"]
        Z["DemoAppPackager<br/><i>[Servicio]</i><br/>zip README + index.html"]
        R["AppRequestRepository<br/><i>[JPA]</i><br/>updates condicionales accept/deliver"]
        M["AppRequest · AppRequestStatus<br/><i>[Modelo]</i>"]
        EP["EventPublisher<br/><i>[Puerto]</i>"]
        KEP["KafkaEventPublisher<br/><i>[Adaptador]</i><br/>fire-and-forget"]
        OE["OperationEvent<br/><i>[Contrato de evento]</i>"]
    end

    F --> SEC --> C --> S
    S --> R --> M
    S --> Z
    S --> EP -.-> KEP
    KEP --> OE
    R --> PG[("Supabase · solicitud")]
    KEP --> KF[("Kafka · operaciones")]
```

## Endpoints

| Método | Ruta | Rol | Resultado |
|---|---|---|---|
| POST | `/api/solicitudes` | SOLICITANTE | `200`, estado `PUBLICADA` · evento `REQUEST_CREATED` |
| GET | `/api/solicitudes/mias` | SOLICITANTE | Mis solicitudes |
| GET | `/api/solicitudes/{id}` | SOLICITANTE | Detalle (`404` si no es mía). Lo usa ms-payments |
| GET | `/api/solicitudes/{id}/descarga` | SOLICITANTE | Zip si está `PAGADA`, `402` si no · `REQUEST_DOWNLOADED` |
| GET | `/api/solicitudes/disponibles` | DESARROLLADOR | Solicitudes `PUBLICADA` |
| GET | `/api/solicitudes/asignadas` | DESARROLLADOR | Mis trabajos |
| POST | `/api/solicitudes/{id}/aceptar` | DESARROLLADOR | `ACEPTADA` o `409` · `REQUEST_ACCEPTED` |
| POST | `/api/solicitudes/{id}/entregar` | DESARROLLADOR | `ENTREGADA`, `403` si no es mía o `409` · `REQUEST_DELIVERED` |
| GET | `/api/admin/solicitudes` | ADMIN | Todas |

**Concurrencia:** aceptar y entregar son `UPDATE ... WHERE estado = <anterior>` con `@Modifying`. Si dos desarrolladores aceptan a la vez, solo uno actualiza la fila y el otro recibe `409`.

**El paso a `PAGADA` no ocurre aquí.** Lo hace la Lambda `golden-unlock` cuando el consumer `c_desbloqueo` recibe `PAYMENT_APPROVED`.

## Configuración

| Variable | Uso |
|---|---|
| `SUPABASE_DB_URL` / `SUPABASE_DB_USER` / `SUPABASE_DB_PASSWORD` | PostgreSQL (Hikari: máximo 4 conexiones) |
| `COGNITO_USER_POOL_ID` / `COGNITO_APP_CLIENT_ID` | Validación del JWT |
| `API_SECRET` | Valor esperado en `x-api-secret` |
| `KAFKA_BOOTSTRAP_SERVERS` | `10.0.0.222:9092` (EC2 Kafka, IP privada) |
| `EVENTS_ENABLED` | `true` para publicar en la auditoría |

Las variables se cargan desde `ms-goldenoddjobs-usuarios/infra/.env` en la EC2.

## Probar y desplegar

```bash
mvn clean test
```

`.github/workflows/ci-cd.yml`:
1. **test** (`ubuntu-latest`).
2. **deploy** (runner self-hosted `apps`): `git pull`, `docker-compose up -d --build --force-recreate --no-deps ms-goldenoddjobs-solicitudes` y espera el log `Started RequestsApplication`.
