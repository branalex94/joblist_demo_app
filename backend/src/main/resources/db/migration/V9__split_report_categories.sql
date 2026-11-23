-- Categorías de reporte por tipo de objetivo: una lista para ofertas y otra para usuarios (PRIVACY y OTHER aplican
-- a ambos; ILLEGAL solo a ofertas). Se reemplaza el CHECK y se convierten los reportes existentes según su
-- target_type, todo en la misma versión para que el CHECK viejo no quede suelto si la conversión falla.

ALTER TABLE moderation_reports DROP CONSTRAINT moderation_reports_category_check;

UPDATE moderation_reports
SET category = CASE category
    WHEN 'FRAUD' THEN 'SCAM'
    WHEN 'MISLEADING' THEN 'FALSE_INFORMATION'
    WHEN 'ABUSIVE' THEN 'INAPPROPRIATE_CONTENT'
    ELSE category
END
WHERE target_type = 'OFFER';

UPDATE moderation_reports
SET category = CASE category
    WHEN 'FRAUD' THEN 'SCAM_ATTEMPT'
    WHEN 'SPAM' THEN 'SUSPICIOUS_BEHAVIOR'
    WHEN 'MISLEADING' THEN 'SUSPICIOUS_BEHAVIOR'
    WHEN 'ABUSIVE' THEN 'HARASSMENT'
    WHEN 'ILLEGAL' THEN 'OTHER'
    ELSE category
END
WHERE target_type = 'USER';

ALTER TABLE moderation_reports
    ADD CONSTRAINT moderation_reports_category_check CHECK (category IN (
        'SUSPICIOUS_OFFER', 'FALSE_INFORMATION', 'INAPPROPRIATE_CONTENT', 'SCAM', 'SPAM', 'ILLEGAL',
        'IMPERSONATION', 'HARASSMENT', 'SUSPICIOUS_BEHAVIOR', 'SCAM_ATTEMPT', 'PRIVACY', 'OTHER'));
