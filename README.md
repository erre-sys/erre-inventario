# erre-inventario

Microservicio de **inventario** de Food in House: insumos, unidades y conversiones, rendimientos, proveedores, compras y kardex. Diseño: documento de Discovery (Outline, colección Producto) y ADR 0022 a 0025 en `erre-infra`.

## Requisitos
- **Java 25**: el archivo `.java-version` lo fija con jenv.
- **Docker** (Colima): las pruebas y el desarrollo local levantan PostgreSQL con Testcontainers. `colima start --cpu 2 --memory 3 --vm-type vz`.

## Comandos
| Para qué | Comando |
|---|---|
| Compilar, probar y verificar todo | `./mvnw verify` |
| Formatear el código | `./mvnw spotless:apply` |
| Correr el servicio en local (con PostgreSQL en un contenedor) | `./mvnw spring-boot:test-run` |

Nunca se guardan bases de datos, volcados ni archivos `.env` en el repo.

## Arquitectura
Hexagonal, en un solo módulo. `ArquitecturaTest` (ArchUnit) hace fallar el build si se rompe:
- `dominio`: modelo y reglas. Sin Spring, sin JPA, sin Lombok.
- `aplicacion`: casos de uso.
- `infraestructura`: REST, persistencia JPA (único lugar con Lombok) y configuración.

Records para el dominio, los comandos y las respuestas; Lombok solo en las entidades JPA, sin `@Data` (`lombok.config`).

## Eventos (ADR 0031)

Contrato: `src/main/resources/asyncapi/inventory-events.yaml`. El código común (outbox, aplicación única, DLQ) viene de `erre-template-micro`.

| Evento | Cuándo |
|---|---|
| `inventory.unit.changed` | Se crea o cambia una unidad de medida |
| `inventory.item.changed` | Se crea o cambia un insumo, también su rendimiento |
| `inventory.item-cost.changed` | Cambia un costo: compra confirmada o anulada, producción, ajuste |
| `inventory.production.applied` | Una tanda de erre-recetas se produjo |
| `inventory.production.rejected` | Una tanda de erre-recetas no se produjo (`INSUFFICIENT_STOCK` o `INVALID_BATCH`); no se aplicó nada |

- **Escucha** `recipes.production.registered` en la cola `inventario`. Una misma tanda se produce una sola vez, aunque llegue en dos eventos: la tabla `recipe_production` tiene el id de la tanda como clave primaria.
- **Carga inicial** de los servicios que guardan una copia: `POST /event-replays` (ADMIN) vuelve a publicar todas las unidades, los insumos y sus costos.
- **Se encienden** con `EVENTS_ENABLED=true` y `EVENTS_QUEUE=inventario` en el despliegue; mientras tanto, los eventos esperan en el outbox.

## Flujo de trabajo
Gitflow: ramas `feature/*` → PR con **squash** a `develop`; `release/*` y `hotfix/*` → PR con **merge commit** a `main`. Commits con *Conventional Commits* (`feat:`, `fix:`, `docs:`…).

## Licencia
[AGPL-3.0](LICENSE).
