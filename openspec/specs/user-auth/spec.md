# user-auth Specification

## Purpose

Define la gestión segura de cuentas y sesiones para que personas y empresas puedan acceder a las funciones de la bolsa de trabajo según su estado y verificación.

## Requirements

### Requirement: Registro de cuenta
El sistema SHALL permitir registrar una cuenta con nombre, teléfono y credenciales, y SHALL validar que el teléfono no esté asociado a otra cuenta activa.

#### Scenario: Registro válido
- **WHEN** una persona envía datos válidos y un teléfono disponible
- **THEN** el sistema crea una cuenta pendiente de verificación y confirma el registro sin exponer credenciales

### Requirement: Verificación de teléfono
El sistema SHALL verificar la posesión del teléfono mediante un código de un solo uso, con expiración y límites de intentos y reenvíos.

#### Scenario: Código correcto vigente
- **WHEN** la persona envía el código vigente asociado a su registro
- **THEN** el sistema marca el teléfono como verificado

#### Scenario: Código inválido o expirado
- **WHEN** el código no coincide, expiró o se excedió el límite de intentos
- **THEN** el sistema rechaza la verificación sin revelar información que facilite enumerar cuentas

### Requirement: Inicio, renovación y cierre de sesión
El sistema SHALL autenticar credenciales válidas, emitir credenciales de sesión de duración limitada, permitir su renovación y revocarlas al cerrar sesión.

#### Scenario: Inicio de sesión válido
- **WHEN** una cuenta activa presenta credenciales válidas
- **THEN** el sistema inicia sesión y devuelve las credenciales de sesión

#### Scenario: Cierre de sesión
- **WHEN** una persona autenticada cierra sesión
- **THEN** el sistema revoca la credencial renovable asociada y deja de aceptarla

### Requirement: Estado de cuenta y autorización
El sistema SHALL distinguir cuentas activas, suspendidas e inactivas, y SHALL denegar acceso autenticado a cuentas suspendidas o inactivas.

#### Scenario: Acceso de cuenta suspendida
- **WHEN** una cuenta suspendida intenta iniciar sesión o renovar su sesión
- **THEN** el sistema deniega el acceso

### Requirement: Verificación de empresa
El sistema SHALL permitir registrar información de empresa y solicitar su verificación, y SHALL habilitar acciones exclusivas de empresas verificadas solo después de una decisión administrativa aprobatoria.

#### Scenario: Empresa aprobada
- **WHEN** un administrador aprueba la información de una empresa
- **THEN** el sistema registra el estado verificado y habilita las funciones reservadas a empresas verificadas

#### Scenario: Empresa pendiente o rechazada
- **WHEN** una empresa no está verificada o su verificación fue rechazada
- **THEN** el sistema deniega las funciones reservadas a empresas verificadas

### Requirement: Gestión del perfil de cuenta
El sistema SHALL permitir a una persona autenticada consultar y actualizar solo los datos editables de su propio perfil.

#### Scenario: Actualización de perfil propio
- **WHEN** la persona actualiza campos válidos de su perfil
- **THEN** el sistema guarda los cambios sin alterar teléfono verificado, roles ni estado administrativo

### Requirement: Protección de credenciales y datos de identidad
El sistema SHALL almacenar credenciales mediante hash resistente a ataques de fuerza bruta y SHALL excluir credenciales, documentos y datos de verificación de respuestas públicas y tokens de acceso.

#### Scenario: Consulta pública de perfil
- **WHEN** un cliente consulta información pública de una cuenta
- **THEN** la respuesta no contiene contraseña, documento, dirección exacta ni evidencia de identidad
