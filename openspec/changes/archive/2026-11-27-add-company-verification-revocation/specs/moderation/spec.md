# Spec Delta

## ADDED Requirements

### Requirement: Aviso y registro de la revocación de una verificación
El sistema SHALL avisar a la empresa de la revocación de su verificación con un aviso de moderación y SHALL registrar en el historial de moderación la revocación y la inactivación de cada oferta, con quien las hizo, el motivo y el instante.

#### Scenario: La empresa recibe un aviso
- **WHEN** se revoca la verificación de una empresa
- **THEN** la empresa recibe un aviso de moderación sobre su cuenta con la acción `COMPANY_VERIFICATION_REVOKED` y el motivo, visible en `GET /notifications/mine`, que la interfaz rotula «Se revocó la verificación de tu empresa»

#### Scenario: El historial registra la revocación
- **WHEN** se revoca la verificación de una empresa con dos ofertas `JOB` activas
- **THEN** `GET /admin/actions` muestra un registro `COMPANY_VERIFICATION_REVOKED` sobre la cuenta, con el moderador como actor y el motivo, y un registro `INACTIVATED` por cada una de las dos ofertas, con el mismo actor y motivo

#### Scenario: Todo o nada
- **WHEN** la revocación falla en cualquier paso
- **THEN** la verificación sigue `VERIFIED`, la cuenta conserva el rol, las ofertas conservan su estado y no se registra ningún aviso ni acción
