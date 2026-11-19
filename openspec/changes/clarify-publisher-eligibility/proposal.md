# Proposal

## Why

La sección 6 dice "puede publicar empresas certificadas", pero la sección 3 dice que cualquier usuario puede publicar ofertas laborales y de servicios. Hoy cualquier cuenta activa, verificada y con términos aceptados publica cualquier tipo de oferta; verificar la empresa solo habilita ver el contacto del postulante.

## Decisiones confirmadas

- **Ofertas de empleo (`JOB`):** solo empresas verificadas (rol `EMPLOYER`).
- **Ofertas de servicios (`SERVICE`):** cualquier usuario verificado (teléfono verificado, cuenta activa, términos aceptados).
- **Comerciantes sin NIT:** se aceptan con su RUT, que funciona como NIT en la verificación de empresa. No se crea una verificación alterna de "negocio". Separar el número del dígito de verificación para no generar fricción es un change aparte: `split-tax-id-check-digit`.
- **Ofertas `JOB` existentes:** no hay ofertas reales; se despliega desde cero. No se necesita regla de transición, migración ni script.
- **Revocar la verificación:** fuera de alcance. Hoy solo se puede rechazar una solicitud `PENDING`; no existe un camino de `VERIFIED` a revocado. Se define en el change futuro `add-company-verification-revocation`.

## What Changes

- Validar en el backend que una oferta `JOB` solo la cree o edite una cuenta con rol `EMPLOYER` vigente; cualquier otro caso responde 403 con un mensaje que invite a verificar la empresa con NIT o RUT.
- Mantener los requisitos actuales para `SERVICE`.
- En el formulario de publicación, mostrar el tipo `JOB` solo a empresas verificadas; para el resto, mostrar un acceso a "Verificar mi empresa".

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `job-offers`: requisitos para publicar según el tipo de oferta.

## Impact

- Backend: `UserAccount` (regla por tipo), `OfferService.create/update`.
- Frontend: `publish-offer-page`.
- **Producto:** quien no tenga NIT ni RUT no podrá publicar vacantes; sí puede publicar servicios.

## Dependencias

- Depende de `add-admin-company-verification-ui` (archivado): sin él nadie llega a `EMPLOYER`.
- Conviene después de `split-tax-id-check-digit` para que el acceso "Verificar mi empresa" ya acepte el RUT sin fricción.
