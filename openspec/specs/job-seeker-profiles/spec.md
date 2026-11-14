# job-seeker-profiles Specification

## Purpose

Permite a las personas indicar que buscan empleo, describir su experiencia y disponibilidad, y controlar su exposición ante quienes buscan trabajadores.

## Requirements

### Requirement: Creación y edición de perfil laboral
El sistema SHALL permitir que una persona autenticada cree y actualice su perfil laboral con habilidades, experiencia, disponibilidad y descripción personal.

#### Scenario: Perfil laboral válido
- **WHEN** una persona guarda información laboral válida
- **THEN** el sistema asocia el perfil a su cuenta y confirma su disponibilidad actual

### Requirement: Activación de búsqueda laboral
El sistema SHALL permitir al titular activar o desactivar su disponibilidad para trabajar.

#### Scenario: Persona desactiva búsqueda
- **WHEN** la persona desactiva su disponibilidad
- **THEN** el perfil deja de aparecer en consultas de personas disponibles

### Requirement: Consulta autorizada de perfiles laborales
El sistema SHALL limitar la búsqueda de perfiles laborales a usuarios autenticados y SHALL devolver solo la información que el titular haya autorizado para mostrar.

#### Scenario: Usuario autenticado busca trabajadores
- **WHEN** consulta perfiles disponibles
- **THEN** recibe perfiles activos sin teléfono, documento, dirección exacta ni datos usados para verificar identidad

#### Scenario: Visitante consulta perfiles
- **WHEN** una persona no autenticada intenta buscar perfiles laborales
- **THEN** el sistema deniega la consulta o devuelve únicamente información pública no identificable
