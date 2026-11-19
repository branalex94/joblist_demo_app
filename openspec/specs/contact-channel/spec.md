# contact-channel Specification

## Purpose

Define cómo la plataforma genera el enlace de contacto por WhatsApp y el correo empresarial, y en qué condiciones se entrega cada canal, sin exponer datos de contacto a quien no está autorizado.

## Requirements

### Requirement: Enlace de WhatsApp del contacto autorizado
El sistema SHALL generar un enlace `https://wa.me/<numero>?text=<mensaje>` con el teléfono del postulante en dígitos E.164 sin `+`, y SHALL entregarlo solo en las mismas condiciones en que entrega el teléfono.

#### Scenario: Teléfono con indicativo
- **WHEN** el teléfono guardado es `+573001234567`
- **THEN** el enlace usa el número `573001234567`

#### Scenario: Teléfono nacional sin indicativo
- **WHEN** el teléfono guardado es `3001234567`, sin `+` y de 10 dígitos
- **THEN** el enlace antepone el indicativo por defecto configurado y usa `573001234567`

#### Scenario: Mensaje prellenado
- **WHEN** se genera el enlace para una postulación a la oferta "Auxiliar de bodega"
- **THEN** el parámetro `text` contiene la plantilla configurada con el título de la oferta, codificada para URL

### Requirement: WhatsApp solo de la empresa al postulante
El sistema SHALL NOT entregar al postulante ningún teléfono ni enlace de WhatsApp de la empresa.

#### Scenario: Postulante consulta una oferta
- **WHEN** un postulante consulta el detalle de la oferta a la que se postuló
- **THEN** la respuesta no incluye teléfono ni enlace de WhatsApp del autor de la oferta

### Requirement: Correo empresarial opcional
El sistema SHALL permitir que una oferta de empleo incluya un correo empresarial opcional como canal para que los postulantes escriban a la empresa, y SHALL mostrarlo en el detalle público de la oferta.

#### Scenario: Oferta con correo
- **WHEN** una oferta de empleo tiene `contactEmail`
- **THEN** su detalle público lo incluye

#### Scenario: Oferta sin correo
- **WHEN** una oferta no tiene `contactEmail`
- **THEN** su detalle público devuelve `contactEmail` nulo
