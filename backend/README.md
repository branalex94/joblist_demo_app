# Backend

API REST con Java 17, Spring Boot, Spring Security, Spring Data JPA y PostgreSQL.

## Requisitos

- JDK 17
- Docker Desktop para levantar el stack completo desde la raíz del proyecto, o una instancia PostgreSQL local
- Maven Wrapper incluido en `mvnw.cmd`

## Configuración

El modo recomendado para desarrollo local es `docker compose up --build` desde la raíz del proyecto. Para ejecutar solo la API contra una base local, usa:

```powershell
$env:DB_URL = 'jdbc:postgresql://localhost:5432/bolsa_trabajo'
$env:DB_USERNAME = 'postgres'
$securePassword = Read-Host 'Password PostgreSQL' -AsSecureString
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', $securePassword).Password
```

El perfil local usa por defecto el usuario `postgres` y la contraseña `bolsa-trabajo-local`; sobreescribe esos valores con variables de entorno si tu instancia usa otras credenciales. Los perfiles distintos de `local` requieren `DB_USERNAME` y `DB_PASSWORD` explícitos.

No agregues credenciales reales ni claves privadas al repositorio. Los valores de desarrollo deben mantenerse solo en la terminal local.

En el perfil `local` la primera ejecución genera una pareja RSA de desarrollo en `backend/.local-keys/`; Git ignora esa carpeta y las claves se conservan para que las sesiones sigan siendo válidas entre reinicios. Para otros perfiles configura `JWT_PRIVATE_KEY_LOCATION` y `JWT_PUBLIC_KEY_LOCATION` con archivos PEM protegidos fuera del repositorio. No actives el perfil `local` en producción.

## Base de datos

El esquema lo crean las migraciones de Flyway en `src/main/resources/db/migration` al arrancar; Hibernate solo lo valida (`ddl-auto=validate`). Cada cambio en una entidad necesita su migración. Consulta [migraciones de base de datos](../docs/database-migrations.md) para las convenciones, el primer despliegue en producción y la adopción de bases existentes.

## Sesiones

El access token firmado vence en una hora. El refresh token opaco vence en siete días, se almacena únicamente como hash SHA-256 y se rota al renovarlo. Cerrar sesión revoca el refresh token presentado; reutilizar un token ya rotado revoca los refresh tokens restantes de esa cuenta.

## Desarrollo

```powershell
.\mvnw.cmd spring-boot:run
```

Para compilar y ejecutar las pruebas:

```powershell
.\mvnw.cmd verify
```

`SchemaMigrationTest` levanta PostgreSQL 16 con Testcontainers, aplica las migraciones y valida las entidades; necesita Docker y se omite si no está disponible.
