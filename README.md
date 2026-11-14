# Bolsa de trabajo Pto. Asís

Aplicación web para publicar ofertas de trabajo y servicios, crear perfiles laborales y gestionar postulaciones con moderación.

## Proyectos

- `backend/`: API REST Spring Boot, Java 17, Spring Security, PostgreSQL y JPA.
- `frontend/`: aplicación Angular con Tailwind y componentes basados en la guía visual de referencia.
- `docs/`: alcance funcional del MVP, referencia de API, despliegue y pendientes (`docs/TODO.md`).
- `scripts/`: utilidades de desarrollo, como la prueba de extremo a extremo de la API.

Los proyectos de referencia se usan como guía para adaptar autenticación, estructura API, estilos y componentes. No son dependencias de ejecución de esta aplicación.

La [referencia de API, permisos, configuración y ejecución](docs/api.md) describe los endpoints del MVP y sus reglas de seguridad.
La [guía de despliegue en Render](docs/deploy-render.md) contiene los pasos de configuración para la nube y las limitaciones actuales del perfil de producción.

## Configuración local

Requiere Docker Desktop. Opcionalmente copia `.env.example` como `.env` y cambia las credenciales locales. Después ejecuta:

```powershell
docker compose up --build
```

La aplicación estará en `http://localhost:4200`, la API en `http://localhost:8080/api` y PostgreSQL en `localhost:5432`. Los datos y las claves JWT locales se conservan en volúmenes Docker al reiniciar. Para apagar los servicios manteniendo los datos ejecuta `docker compose down`.

En local no se envían SMS: el código de verificación aparece en el log del backend. Para moderar ofertas, reportes o verificaciones de empresa necesitas una cuenta administradora; ambos procedimientos están en [Ejecución local](docs/api.md#ejecución-local), junto con el script `scripts/e2e-api.ps1` que verifica los flujos principales de la API.

Para desarrollar frontend o backend fuera de Docker, consulta `backend/README.md` y `frontend/README.md`. No guardes credenciales reales ni claves privadas en el repositorio.

> **Producción:** aún no hay proveedor de SMS integrado, por lo que el backend no inicia con el perfil `prod`. Consulta la sección correspondiente de la [guía de despliegue en Render](docs/deploy-render.md) antes de desplegar.
