package co.brandon.bolsatrabajo.auth.dto;

import java.util.List;

import co.brandon.bolsatrabajo.auth.domain.AccountStatus;

/** La cuenta propia. {@code id} y {@code roles} evitan que el cliente decodifique el token para conocerlos. */
public record AccountResponse(long id, String fullName, String phone, boolean phoneVerified, AccountStatus status,
        List<String> roles) {}
