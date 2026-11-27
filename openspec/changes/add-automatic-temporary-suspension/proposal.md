# Proposal

## Why

La sección 8F dice que un usuario reportado numerosas veces se suspende temporalmente y, si reincide, de forma permanente. Hoy solo existe una regla automática (5 reportes nuevos tras una suspensión temporal → permanente), y la primera suspensión temporal depende de que un administrador la aplique a mano.

## Decisiones confirmadas

Escalera de sanciones automáticas por disparo (*trigger*):

| Disparo | Sanción |
|---|---|
| 1.º | Advertencia (aviso al usuario) |
| 2.º | Suspensión temporal de 7 días |
| 3.º | Suspensión temporal de 30 días |
| 4.º | Suspensión permanente, con posibilidad de apelación |

## What Changes

- Reemplazar la regla actual de reincidencia por la escalera anterior.
- Definir un disparo como "la cuenta acumula K reportantes únicos desde la última sanción" (K configurable).
- Llevar el nivel de sanción de cada cuenta (ej. `sanctionLevel`) y la fecha de la última sanción, para contar solo reportes posteriores.
- Al vencer una suspensión temporal, restaurar la cuenta (ya existe `restoreExpiredSuspension`) sin bajar el nivel.
- Registrar cada sanción como `SYSTEM` en el historial y avisar al usuario con el motivo (8H).
- Permitir apelar cualquier nivel. Si se acepta la apelación, revertir la sanción y bajar un nivel.
- La advertencia automática reutiliza la acción `WARN` de `add-user-warnings` (#15, archivado): ya existen la acción `WARN` en el historial, el aviso `USER` / `WARN` y el conteo `warningCount`, calculado desde el historial. Este change **decide si una advertencia manual avanza el nivel de sanción** y de dónde sale el nivel; #15 no lo definió a propósito.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: sanciones progresivas automáticas por reportes acumulados (reemplaza la regla actual de reincidencia).

## Impact

- Backend: `ReportService.applyRepeatOffenderRule` (se reescribe), `UserAccount` (nivel de sanción), `ModerationService.resolveAppeal`, consultas de conteo de reportantes.
- Depende de `add-user-warnings`.
- Relación con `add-temporary-suspension-ui`: las sanciones manuales del administrador también deberían avanzar el nivel.

## Configuración para producción

| Variable | Valor inicial | Uso |
|---|---|---|
| `APP_MODERATION_SANCTION_TRIGGER_REPORTERS` | por definir | Reportantes únicos (K) que constituyen un disparo |
| `APP_MODERATION_SANCTION_LADDER` | `WARN,P7D,P30D,PERMANENT` | Escalera de sanciones |

## Pendientes

- Ver `docs/TODO.md`: valor de K, si cuentan reportes abiertos o solo los validados por un moderador (riesgo de reportes coordinados), si el nivel caduca con el tiempo, y si las sanciones manuales avanzan el nivel.
