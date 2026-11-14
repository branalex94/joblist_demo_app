# Proposal

## Why

La plataforma podrá ser operada por entidades públicas (alcaldías, municipios, SENA u otras) que disponen una bolsa de trabajo para su territorio. Se decidió el modelo **una instancia por entidad**: cada entidad tiene su propio despliegue y su propia base de datos, con cuentas independientes, sin identidad global ni visibilidad regional. Hoy la aplicación está pensada para un solo despliegue en Puerto Asís:
- el nombre del municipio aparece fijo en el frontend (`app.routes.ts`, `offers-page`, `design-guide`)
- la configuración del frontend (`environment.production.ts`) se fija en tiempo de compilación, lo que obligaría a un build por entidad
- no hay guía para dar de alta una entidad nueva

## Decisiones confirmadas

- **Una instancia por entidad (silo):** frontend, backend y base de datos propios por entidad.
- **Cuentas independientes:** una persona puede tener cuenta en dos entidades; cada entidad verifica a sus usuarios.
- **Ofertas, moderación, categorías y umbrales** son propios de cada entidad.
- **Sin identidad global ni visibilidad regional.**
- **Una imagen, N configuraciones:** todo lo propio de una entidad sale de configuración o de su base de datos, nunca del código.

## What Changes

- **Configuración del backend por entidad:**
  - identidad (nombre de la entidad, municipio y departamento por defecto)
  - indicativo telefónico
  - credenciales del proveedor de SMS (cada entidad paga los suyos)
  - umbrales de moderación, dominio y CORS
- **Configuración del frontend en tiempo de ejecución:**
  - el frontend carga al iniciar un `config.json` servido por el contenedor (generado desde variables de entorno al arrancar nginx), con `apiUrl` y la marca
  - la misma imagen sirve a cualquier entidad
- **Marca por entidad:** nombre visible, municipio, logo, color primario, texto de pie de página y título de la pestaña.
- **Eliminar referencias fijas** a "Puerto Asís": título de ruta, cabecera de `offers-page` y placeholder de municipio. La guía de diseño se resuelve en `add-public-and-user-dashboards`.
- **Municipio en las ofertas:** usar por defecto el municipio de la entidad.
- **Guía de alta de una entidad nueva** (`docs/onboarding-entidad.md`):
  1. crear la base de datos
  2. generar las claves JWT propias
  3. configurar las variables
  4. desplegar las imágenes
  5. ejecutar migraciones
  6. crear el administrador inicial (`bootstrap-platform-admin`)
  7. cargar categorías y palabras sensibles iniciales
  8. verificar con una prueba de humo
- **Plantilla de variables** (`deploy/entity.env.example`) con todas las variables por entidad documentadas.
- **Guía de actualización:** cómo desplegar una nueva versión en todas las entidades (mismo tag de imagen, migraciones por entidad).

## Capabilities

### New Capabilities

- `entity-deployment`: configuración por entidad, marca en tiempo de ejecución y procedimiento de alta de una entidad.

### Modified Capabilities

- `job-offers`: el municipio por defecto de las ofertas proviene de la configuración de la entidad.

## Impact

- Frontend: servicio de configuración cargado con `APP_INITIALIZER` (o `provideAppInitializer`), reemplazo de `environment.apiUrl` en `api-http.service.ts`, marca en el layout, `Dockerfile`/`nginx.conf` (generación de `config.json` al arrancar).
- Backend: propiedades `app.entity.*` en `application.properties`, endpoint público opcional `GET /api/public/entity` si la marca debe venir del backend.
- Operación: `docker-compose.yml` parametrizado, plantilla de variables, documentos de alta y actualización; actualizar `docs/deploy-render.md`.
- Depende de `adopt-database-migrations` (migraciones por entidad) y de `bootstrap-platform-admin` (admin inicial por entidad).
- Se coordina con `add-sms-verification-provider` (credenciales por entidad) y `add-public-and-user-dashboards` (layout con marca).
- **Fuera de alcance:** tenancy en un solo runtime (routing de datasource por *Host*), catálogo central de entidades, panel de operador multi-entidad. El diseño no debe impedir dar ese paso más adelante.

## Configuración para producción (por entidad)

| Variable | Ejemplo | Uso |
|---|---|---|
| `ENTITY_NAME` | `Alcaldía de Puerto Asís` | Nombre de la entidad operadora |
| `ENTITY_MUNICIPALITY` | `Puerto Asís` | Municipio por defecto |
| `ENTITY_DEPARTMENT` | `Putumayo` | Departamento |
| `BRAND_DISPLAY_NAME` | `Bolsa de trabajo Puerto Asís` | Nombre visible |
| `BRAND_LOGO_URL` | `/assets/logo.svg` | Logo |
| `BRAND_PRIMARY_COLOR` | `#0f766e` | Color principal |
| `APP_PUBLIC_URL` | `https://empleo.puertoasis.gov.co` | Dominio de la instancia |
| `API_URL` | `/api` | URL de la API para el frontend |
| `CORS_ALLOWED_ORIGINS` | `https://empleo.puertoasis.gov.co` | Origen permitido |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | | Base de datos propia |
| `JWT_PRIVATE_KEY_LOCATION`, `JWT_PUBLIC_KEY_LOCATION` | | Claves propias por entidad |
| `APP_CONTACT_DEFAULT_COUNTRY_CODE` | `57` | Indicativo |
| `SMS_*` | | Cuenta de SMS de la entidad (`add-sms-verification-provider`) |
| `APP_MODERATION_*` | | Umbrales de la entidad |

## Pendientes

- Ver `docs/TODO.md`: la marca (logo, colores) se define por variables de entorno o se administra desde la UI del administrador de la entidad, y los términos y condiciones y la política de datos son propios de cada entidad.
