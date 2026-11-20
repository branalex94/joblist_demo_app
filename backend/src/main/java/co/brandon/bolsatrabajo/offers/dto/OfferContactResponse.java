package co.brandon.bolsatrabajo.offers.dto;

/** El contacto del autor de una oferta de servicio: su teléfono y el enlace de WhatsApp con el mensaje prellenado. */
public record OfferContactResponse(String phone, String whatsappUrl) {}
