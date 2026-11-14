# Proposal

## Why

La sección 6 dice "puede publicar empresas certificadas", pero la sección 3 dice que cualquier usuario puede publicar ofertas laborales y de servicios. Hoy cualquier cuenta activa, verificada y con términos aceptados publica cualquier tipo de oferta; verificar la empresa solo habilita ver el contacto del postulante.

## Decisiones confirmadas

- **Ofertas de empleo (`JOB`):** solo empresas verificadas (rol `EMPLOYER`).
- **Ofertas de servicios (`SERVICE`):** cualquier usuario verificado (teléfono verificado, cuenta activa, términos aceptados).

## What Changes

- Validar en el backend que una oferta `JOB` solo la cree o edite una cuenta con rol `EMPLOYER` vigente; cualquier otro caso responde 403 con un mensaje que invite a verificar la empresa.
- Mantener los requisitos actuales para `SERVICE`.
- En el formulario de publicación, mostrar el tipo `JOB` solo a empresas verificadas; para el resto, mostrar un acceso a "Verificar mi empresa".
- Definir qué pasa con ofertas `JOB` existentes de cuentas sin rol `EMPLOYER` y con ofertas `JOB` activas si se revoca la verificación de la empresa.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `job-offers`: requisitos para publicar según el tipo de oferta.

## Impact

- Backend: `UserAccount` (regla por tipo), `OfferService.create/update`, `CompanyVerificationService` (efecto de revocar).
- Frontend: `publish-offer-page`.
- **Producto:** los pequeños comerciantes sin NIT no podrán publicar vacantes. Pueden publicar servicios o verificar su negocio (ver `docs/TODO.md`).
- **Datos:** las ofertas `JOB` existentes de autores sin rol `EMPLOYER` necesitan una regla de transición.

## Configuración para producción

- Antes de desplegar, ejecutar un script que pase a `INACTIVE` (o deje como están, según se decida) las ofertas `JOB` de autores sin rol `EMPLOYER`.

## Pendientes

- Ver `docs/TODO.md`: verificación para comerciantes sin NIT, transición de ofertas existentes y efecto de revocar la verificación.
