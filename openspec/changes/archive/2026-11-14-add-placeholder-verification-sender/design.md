# Design

## Context

Ver `proposal.md` (Why) para la motivación. Estado actual relevante:

- `PhoneVerificationService` inyecta una interfaz `PhoneVerificationSender` y llama `send(phone, code)` al emitir un código. Los límites (60 s entre reenvíos, 3 por ventana de 15 min, vigencia `security.verification.code-ttl`, 10 min por defecto) viven en el servicio y no cambian.
- La única implementación es `LocalPhoneVerificationSender` con `@Profile("local")`, que escribe a nivel DEBUG; `application-local.properties` sube ese logger a DEBUG.
- `application.properties` define `spring.profiles.default=local` y **no existe** `application-prod.properties`. "prod" es solo un valor de `SPRING_PROFILES_ACTIVE`; lo que cambia es la ausencia del perfil `local`.
- Sin ningún bean de `PhoneVerificationSender`, el contexto falla con un `NoSuchBeanDefinitionException` poco explicativo.
- `SchemaMigrationTest` aporta su propio `PhoneVerificationSender` (`NoSmsConfig`), y `PhoneVerificationServiceTest` lo mockea.

## Goals / Non-Goals

**Goals**
- Poder iniciar el backend sin el perfil `local` entregando códigos por log, solo si alguien lo pide expresamente.
- Que el siguiente paso (proveedor SMS) sea agregar una implementación y un valor de la propiedad, sin tocar `PhoneVerificationService`.

**Non-Goals**
- Enmascarar el código o el teléfono en el log (el operador necesita ambos).
- Cambiar límites, vigencia o formato del código.
- Endurecer el riesgo ya existente de `spring.profiles.default=local` (un despliegue sin `SPRING_PROFILES_ACTIVE` corre como `local`). Se anota como riesgo, no se resuelve aquí.
- Un panel o endpoint para que el operador vea códigos: se usa el visor de logs de la plataforma.

## Decisions

### 1. Selección por propiedad `app.verification.sender`, no por perfil

La propiedad (variable de entorno `APP_VERIFICATION_SENDER`) elige el canal. Valores hoy: `log`. Mañana: `sms` (change `add-sms-verification-provider`).

*Alternativa descartada:* `@Profile("prod")` en el sender provisional. Habría hecho que el placeholder se active solo por estar en producción, sin decisión consciente, y mezcla el entorno con el canal de entrega, que son ejes distintos.

### 2. Una fábrica única que decide y falla con mensaje claro

Una clase de configuración expone un único `@Bean PhoneVerificationSender` que lee la propiedad y devuelve la implementación; con valor ausente o desconocido lanza `IllegalStateException` con el texto: nombre de la variable, valores admitidos y la advertencia de que `log` es provisional.

- Un solo punto de decisión, probable con una prueba unitaria sin levantar Spring.
- Agregar `sms` después es un `case` más.
- Evita los dos modos de fallo del enfoque por beans condicionales (sin bean, o dos beans), y sus mensajes.

*Alternativa descartada:* `@ConditionalOnProperty` en cada sender más un `FailureAnalyzer` para traducir `NoSuchBeanDefinitionException`. Funciona, pero añade `spring.factories` y una clase de infraestructura solo para mejorar un mensaje, y el caso "valor desconocido" necesita lógica extra.

### 3. El perfil `local` selecciona `log` desde su archivo de propiedades

`application-local.properties` agrega `app.verification.sender=log`. Así el desarrollo local y Docker Compose (`SPRING_PROFILES_ACTIVE: local`) siguen sin configuración extra, y cualquier otro perfil exige elegir (spec: "Canal de entrega obligatorio al iniciar"). No se nombra `prod` en ningún lugar: el criterio es "no es `local`".

### 4. Sender provisional: `LoggingPhoneVerificationSender`

Reemplaza a `LocalPhoneVerificationSender` (se elimina; no hay dos senders provisionales).

- Nivel **INFO**, para que aparezca con la configuración de logging por defecto de producción. El nivel DEBUG específico de `application-local.properties` deja de hacer falta y se elimina.
- Formato fijo con prefijo buscable, por ejemplo `VERIFICATION_CODE phone=<teléfono> code=<código>`. Solo esos dos datos.
- Si el entorno no es `local`, emite una advertencia al arrancar: los códigos van al log y no se entregan al usuario. En `local` no hay advertencia, para no ensuciar el desarrollo.

*Alternativa descartada:* enmascarar el teléfono. El operador debe saber a quién entregar el código; un teléfono parcial lo obliga a deducirlo.

### 5. Documentación como parte del entregable

`docs/deploy-render.md` deja de recomendar el perfil `local` como parche y documenta la variable y el procedimiento del operador. `docs/api.md` actualiza el texto de "Códigos de verificación en local" (nombre de la clase, nivel de log y la cadena a buscar).

## Risks / Trade-offs

- **Quien lee el log puede verificar cualquier teléfono** → el canal deja de probar posesión del teléfono; pasa a ser una atestación del operador. Aceptable solo para el piloto cerrado. Mitigación: limitar el acceso a los logs de Render y documentarlo como condición del piloto.
- **Códigos y teléfonos en logs (datos personales, retención de la plataforma)** → el código vence en 10 min y en base de datos se guarda solo su hash. Mitigación: no reenviar los logs a servicios externos, y documentar que la retención de logs de Render es el límite.
- **Latencia del operador frente a la vigencia (10 min) y el límite de reenvío (60 s, 3 por 15 min)** → el usuario puede agotar los reenvíos mientras espera. Mitigación: `security.verification.code-ttl` ya es configurable; para el piloto puede subirse sin tocar código.
- **Elegir `log` por inercia y olvidarlo al abrir al público** → el spec obliga a elegirlo explícitamente y se registra una advertencia en cada arranque. El seguimiento natural es `add-sms-verification-provider`.
- **`spring.profiles.default=local`** → un despliegue que olvide `SPRING_PROFILES_ACTIVE` corre como `local` (claves locales, credenciales por defecto). Riesgo previo e independiente de este change; se deja anotado para el despliegue.
- **Conflicto de beans en pruebas** → la fábrica siempre crea un `PhoneVerificationSender`, y `SchemaMigrationTest` define otro. Mitigación: marcar el bean de prueba como `@Primary`.

## Migration Plan

1. Fusionar el change. Sin migraciones de base de datos ni cambios de API.
2. En Render, definir `APP_VERIFICATION_SENDER=log` junto con `SPRING_PROFILES_ACTIVE=prod` y las claves RSA como archivos secretos (ya documentados).
3. Desplegar y verificar: el arranque registra la advertencia; registrar una cuenta de prueba y localizar la línea `VERIFICATION_CODE` en los logs.
4. Rollback: volver a la versión anterior; no hay datos que revertir.
5. Al llegar el SMS real: agregar el valor `sms`, cambiar la variable y retirar el procedimiento manual.

## Open Questions

- ¿Conviene subir `security.verification.code-ttl` para el piloto (por ejemplo a 30 min)? Se decide al ver el tiempo real de entrega; no altera specs, diseño ni tareas.
