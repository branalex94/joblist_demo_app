# Spec Delta

## ADDED Requirements

### Requirement: Filtros de la lista de ofertas desde la dirección
La interfaz SHALL aplicar a la lista de ofertas (`/offers`) los filtros `q` y `categoryId` recibidos en la dirección, mostrarlos en el formulario de filtros y consultar `GET /api/offers` con ellos al abrir la pantalla. Un valor ausente o inválido SHALL ignorarse sin mostrar un error.

#### Scenario: Palabras clave en la dirección
- **WHEN** una persona abre `/offers?q=cocina`
- **THEN** el campo «Palabras clave» muestra `cocina` y la lista se consulta con `q=cocina`

#### Scenario: Categoría en la dirección
- **WHEN** una persona abre `/offers?categoryId=3` y existe la categoría 3
- **THEN** el selector de categoría muestra esa categoría y la lista se consulta con `categoryId=3`

#### Scenario: Categoría inexistente o valor inválido
- **WHEN** la dirección trae un `categoryId` que no es numérico o que no existe en las categorías
- **THEN** la interfaz ignora ese filtro, consulta la lista sin él y no muestra un error

#### Scenario: Sin filtros en la dirección
- **WHEN** una persona abre `/offers` sin parámetros
- **THEN** la lista se consulta sin filtros, como hasta ahora
