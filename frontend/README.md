# Frontend

Aplicación Angular para la bolsa de trabajo.

## Requisitos

- Node.js 22 LTS y npm 10 o posterior. Angular CLI 18 no declara soporte para Node.js 26.

## Desarrollo local

Para levantar frontend, API y PostgreSQL coordinados, ejecuta `docker compose up --build` desde la raíz del repositorio.

Para servir el frontend con Angular CLI:

```powershell
npm ci
npm start
```

La aplicación queda disponible en `http://localhost:4200/`.

## Compilación

```powershell
npm run build
```

La URL base de la API se configura por ambiente en `src/environments/`; no incluyas secretos en el frontend porque esos valores quedan visibles para el navegador.
