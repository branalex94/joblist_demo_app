# Spec Delta

## ADDED Requirements

### Requirement: Las pantallas de acciones no vuelven al patrón anterior
El build SHALL fallar si una pantalla cubierta pide un motivo con un `<textarea` fuera de un diálogo, informa el resultado de una operación con una señal de mensaje fijo (`message`, `success`, `formMessage` o `reasonError`) o usa `window.prompt` o `window.confirm`. La comprobación SHALL formar parte de `npm test` y SHALL indicar el archivo y la línea. La lista de pantallas cubiertas SHALL estar en un solo lugar.

#### Scenario: Un motivo fuera de un diálogo
- **WHEN** la plantilla de una pantalla cubierta contiene un `<textarea`
- **THEN** la comprobación falla con el archivo y la línea, y explica que el motivo se pide en el diálogo de acción

#### Scenario: Un mensaje fijo de resultado
- **WHEN** el componente de una pantalla cubierta declara una señal `message`, `success`, `formMessage` o `reasonError`
- **THEN** la comprobación falla con el archivo y la línea, y explica que el resultado se informa con un toast

#### Scenario: Una ventana del navegador
- **WHEN** una pantalla cubierta llama a `window.prompt` o `window.confirm`
- **THEN** la comprobación falla con el archivo y la línea

#### Scenario: Lo que se queda en la pantalla
- **WHEN** una pantalla cubierta declara `loadError` o un campo de formulario que no es un motivo
- **THEN** la comprobación no falla

#### Scenario: Pantallas cubiertas
- **WHEN** se ejecuta la comprobación
- **THEN** cubre `/admin/users`, `/admin/reports`, `/admin/offers`, `/admin/company-verifications` y `/admin/categories`, y una pantalla fuera de esa lista no se comprueba

#### Scenario: La comprobación se prueba a sí misma
- **WHEN** se ejecutan las pruebas del proyecto
- **THEN** la comprobación tiene pruebas con una plantilla y un componente que la incumplen y otros que la cumplen, de modo que dejar de detectar el patrón anterior también hace fallar el build
