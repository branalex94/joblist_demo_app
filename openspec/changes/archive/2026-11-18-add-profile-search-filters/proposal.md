# Proposal

## Why

La búsqueda de trabajadores solo filtra por texto libre sobre habilidades y experiencia, que la persona escribe como quiere («soldadura», «solda», «welding»). Quien busca no puede acotar por «cocina» o por «más de 5 años» de forma fiable, porque el perfil no guarda esas características como datos estructurados.

## What Changes

- El perfil laboral gana dos etiquetas estructuradas, que el titular elige al editar su perfil:
  - **Años de experiencia** (una sola opción, opcional): menos de 1 año, 1 a 3 años, 3 a 5 años, más de 5 años.
  - **Tipo de habilidad** (obligatorio, de una a tres opciones): cocina y alimentos, construcción y obras, servicio al cliente y ventas, transporte y domicilios, oficios técnicos, cuidado y hogar, administración y contabilidad, belleza, seguridad, educación, otro y **«Sin habilidades destacadas»**. Esta última es para quien no tiene habilidades que destacar y no se combina con otro tipo.
- `GET /api/profiles` acepta dos filtros nuevos, `experienceRanges` y `skillTypes`, cada uno con varios valores. Dentro de un filtro los valores se combinan con «o»; entre filtros y con `q`, con «y».
- La respuesta pública incluye `experienceRange` y `skillTypes` para mostrarlos como etiquetas en la tarjeta.
- La página «Buscar trabajadores» agrega dos selectores desplegables separados, ambos de selección múltiple: «Años de experiencia» y «Tipo de habilidad». Cambiar un filtro vuelve a la página 1.
- La pantalla «Perfil laboral» agrega los dos campos para que el titular etiquete su perfil.
- Los perfiles existentes quedan sin etiquetas y no se les asigna ninguna: siguen apareciendo en la búsqueda sin filtros y por texto, pero no cuando se aplica un filtro de etiqueta. Su titular deberá elegir un tipo de habilidad la próxima vez que guarde el perfil.
- **Cambio de contrato:** `PUT /api/profiles/me` rechaza con 400 un cuerpo sin `skillTypes`. La pantalla de perfil pasa a enviarlo; `scripts/e2e-api.ps1` hoy no usa `/profiles`, así que no se ve afectado (se revisa de todos modos en las tareas).

## Decisiones asumidas (revisar)

- Las etiquetas son **enumeraciones cerradas del backend**, no un catálogo administrable; los textos en español viven en el frontend, igual que `OfferType` (`JOB` → «Empleo»). No se crea un endpoint de opciones.
- Los años de experiencia son **autodeclarados** por rango; no se calculan a partir del texto de experiencia.
- El **tipo de habilidad es obligatorio** al guardar el perfil (decisión del usuario); el rango de experiencia sigue opcional. Esto rompe a quien guarde el perfil sin `skillTypes`; el único cliente conocido es la propia pantalla, que se actualiza en este change.
- «Sin habilidades destacadas» (`NONE`) es una opción más de la lista, exclusiva, y también aparece en el filtro de búsqueda para mantener una sola lista.
- No se rellenan con `NONE` los perfiles existentes: se dejan sin etiquetas hasta que su titular elija, para no afirmar algo que la persona no declaró.
- La lista de doce tipos de habilidad es una propuesta inicial; ajustarla antes de implementar solo cambia el enum, su restricción y el spec.
- «Tipo de habilidad» no reemplaza al texto libre de `skills`: la búsqueda por `q` sigue igual.
- No se filtra por disponibilidad ni por municipio.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `job-seeker-profiles`: etiquetas estructuradas del perfil, filtros de búsqueda y su interfaz.

## Estándares

Aplican: contrato de la API (`api-contract`), `docs/database-migrations.md` (migración Flyway con restricciones de enums en el mismo commit), `docs/frontend_conventions.md` (pantalla o componente en carpeta propia, `.ts`/`.html`/`.css` separados, estados de carga, reutilizar antes de duplicar), y la regla de privacidad de `job-seeker-profiles`. Este change no define ni modifica estándares; introduce un componente compartido de selección múltiple en `shared/ui`.

## Impact

- **Dependencia:** presupone `add-profile-search-ui` (la página `/workers`). Debe implementarse y archivarse antes; sus requisitos son los que este change amplía.
- **Endpoints modificados:**
  - `GET /api/profiles`: parámetros `experienceRanges` y `skillTypes`; un valor desconocido responde 400 `INVALID_PARAMETER`. Mantiene 401 `UNAUTHENTICATED`.
  - `GET /api/profiles/me` y `PUT /api/profiles/me`: campos `experienceRange` y `skillTypes`; en el PUT, un valor fuera de la lista responde 400 `MALFORMED_REQUEST`, y `skillTypes` ausente, vacío, con más de tres tipos distintos o con `NONE` junto a otro tipo responden 400 `VALIDATION_FAILED` con `details`.
  - Todos cumplen el contrato de la API (sobre `ApiResponse`, colección paginada, errores con `code` estable). No se crean `ErrorCode`.
- **Base de datos:** migración `V2` (columna `experience_range`, tabla de tipos de habilidad, restricciones de enum).
- **Backend:** entidad, DTOs, controlador, servicio y consulta de `profiles`; pruebas unitarias, de contrato y de integración con PostgreSQL.
- **Frontend:** `profiles-api.service.ts`, componente `shared/ui/multi-select`, `profile-search-page`, `job-seeker-profile-page` y sus specs.
- **Documentación y scripts:** `docs/api.md` (parámetros, valores válidos, orden sin cambios), `scripts/e2e-api.ps1` si guarda perfiles.

## Configuración para producción

No requiere variables nuevas. La migración `V2` se aplica sola al desplegar (ver `docs/database-migrations.md`).
