package co.brandon.bolsatrabajo.moderation.dto;

/** El contacto de la cuenta de un reporte (el autor de la oferta o la cuenta reportada) para quien lo modera. */
public record ReportContactResponse(long accountId, String accountName, String phone, String whatsappUrl) {}
