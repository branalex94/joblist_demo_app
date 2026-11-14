# Proposal

## Why

El documento de producto pide "proveer métricas para identificar áreas de trabajo con posibilidades" y que el administrador "pueda consultar métricas" (secciones 2 y 3). No existe ningún endpoint ni pantalla de métricas.

## What Changes

- Agregar un endpoint administrativo de métricas agregadas (solo `ADMIN`/`MODERATOR`).
- Métricas propuestas para el MVP:
  - ofertas activas por categoría y tipo (`JOB`/`SERVICE`)
  - ofertas publicadas por periodo
  - postulaciones por categoría
  - perfiles laborales disponibles
  - cuentas registradas y verificadas
  - reportes abiertos y tiempos de revisión
- Agregar una pantalla `admin/metrics` con tarjetas, tablas y filtro por rango de fechas.
- Calcular las métricas con consultas agregadas sobre las tablas existentes, sin datos personales.

## Capabilities

### New Capabilities

- `platform-metrics`: métricas agregadas para administración.

### Modified Capabilities

Ninguna.

## Impact

- Backend: nuevo paquete `metrics` (controller, service, consultas de repositorio).
- Frontend: nueva página en `features/admin`, ruta en `admin.routes.ts`.

## Configuración para producción

No requiere configuración externa. Si se decide usar analítica web (ej. Google Analytics, Plausible), se agregarían variables `ANALYTICS_*` y ajustes de consentimiento.

## Dudas abiertas

1. ¿Qué métricas son imprescindibles? La lista anterior es una propuesta.
2. ¿Las métricas son solo para administración o habrá una versión pública (ej. "categorías con más demanda" en el dashboard público)?
3. ¿Se necesita exportar a CSV?
