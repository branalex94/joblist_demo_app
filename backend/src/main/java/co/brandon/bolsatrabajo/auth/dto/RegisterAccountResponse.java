package co.brandon.bolsatrabajo.auth.dto;

import co.brandon.bolsatrabajo.auth.domain.AccountStatus;

public record RegisterAccountResponse(String message, AccountStatus status) {}
