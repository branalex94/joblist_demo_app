## ADDED Requirements

### Requirement: Cierre de sesión en la interfaz
La interfaz SHALL ofrecer la acción "Cerrar sesión" a toda persona autenticada, y NO SHALL mostrarla a quien no tiene sesión. Al ejecutarla, la interfaz SHALL solicitar la revocación de la credencial renovable, eliminar la sesión local y llevar a la persona a la pantalla por defecto (`/offers`), aunque la revocación falle.

#### Scenario: Acción visible con sesión
- **WHEN** una persona autenticada abre una pantalla que ofrece la acción
- **THEN** la interfaz muestra "Cerrar sesión"

#### Scenario: Acción oculta sin sesión
- **WHEN** una persona sin sesión abre una pantalla que ofrece la acción
- **THEN** la interfaz no muestra "Cerrar sesión"

#### Scenario: Cierre exitoso
- **WHEN** la persona activa "Cerrar sesión" y el servidor revoca la credencial
- **THEN** la interfaz elimina la sesión local y la lleva a `/offers`

#### Scenario: Falla la revocación
- **WHEN** la persona activa "Cerrar sesión" y el servidor no responde o devuelve un error
- **THEN** la interfaz elimina igualmente la sesión local y la lleva a `/offers`

#### Scenario: Cierre en curso
- **WHEN** la persona activa "Cerrar sesión" mientras ya hay un cierre en curso
- **THEN** la interfaz no envía una segunda solicitud

#### Scenario: Pantallas protegidas tras cerrar sesión
- **WHEN** la persona intenta volver a una ruta protegida después de cerrar sesión
- **THEN** la interfaz la envía al inicio de sesión
