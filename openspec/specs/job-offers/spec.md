# job-offers Specification

## Purpose

Define la publicación y consulta de ofertas de trabajo y servicios, incluyendo sus estados, categorías y los datos visibles para cada tipo de usuario.

## Requirements

### Requirement: Creación de oferta
El sistema SHALL permitir crear ofertas a cuentas con perfil completo, teléfono verificado, términos aceptados y sin suspensión.

#### Scenario: Cuenta habilitada publica
- **WHEN** una cuenta que cumple los requisitos envía una oferta válida
- **THEN** el sistema registra la oferta asociada a su autor y determina si requiere revisión antes de publicarla

#### Scenario: Cuenta no habilitada publica
- **WHEN** una cuenta incompleta, no verificada o suspendida intenta publicar
- **THEN** el sistema rechaza la operación

### Requirement: Datos de oferta
El sistema SHALL permitir registrar tipo de publicación, título o cargo, descripción, responsabilidades o servicios ofrecidos, categoría, municipio, contacto del autor, fecha y estado; rango salarial y dirección serán opcionales.

#### Scenario: Oferta válida
- **WHEN** el autor envía los campos obligatorios y valores permitidos
- **THEN** el sistema crea la oferta con fecha de publicación y estado inicial según las reglas de revisión

### Requirement: Edición y cierre de oferta
El sistema SHALL permitir al autor editar o cerrar su oferta mientras su estado y las reglas de moderación lo permitan.

#### Scenario: Autor cierra vacante
- **WHEN** el autor cierra una oferta activa
- **THEN** el sistema marca la oferta como cerrada y deja de ofrecerla como vacante activa

#### Scenario: Usuario ajeno intenta editar
- **WHEN** una persona que no es autora intenta editar o cerrar la oferta
- **THEN** el sistema rechaza la operación

### Requirement: Ciclo de vida de oferta
El sistema SHALL distinguir revisión pendiente, publicada/activa, inactiva, rechazada, retirada y cerrada, y SHALL aplicar transiciones permitidas según autoría y permisos de moderación.

#### Scenario: Primera publicación requiere aprobación
- **WHEN** una publicación queda sujeta a revisión
- **THEN** el sistema la mantiene no visible como oferta pública hasta que sea aprobada

#### Scenario: Oferta rechazada
- **WHEN** un moderador rechaza una oferta
- **THEN** el sistema conserva el motivo y no la muestra en los resultados públicos

### Requirement: Consulta y búsqueda de ofertas
El sistema SHALL permitir consultar ofertas publicadas y filtrar o buscar por texto, categoría, tipo y ubicación, con resultados paginados.

#### Scenario: Búsqueda pública
- **WHEN** una persona busca ofertas
- **THEN** el sistema devuelve solo publicaciones visibles y activas que coinciden con los criterios

### Requirement: Privacidad de datos de oferta
El sistema SHALL ocultar dirección exacta y datos de contacto no públicos a visitantes y SHALL evitar exponer datos sensibles del autor en listados públicos.

#### Scenario: Visitante consulta una oferta
- **WHEN** una persona no autenticada consulta una oferta
- **THEN** el sistema devuelve información pública sin teléfono ni dirección exacta privados

### Requirement: Categorías de oferta
Toda oferta SHALL pertenecer a una categoría activa y el sistema SHALL permitir consultar las categorías disponibles.

#### Scenario: Categoría desactivada
- **WHEN** se desactiva una categoría
- **THEN** no puede asignarse a nuevas ofertas y las ofertas existentes conservan su referencia histórica
