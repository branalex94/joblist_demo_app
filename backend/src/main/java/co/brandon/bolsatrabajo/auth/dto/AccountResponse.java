package co.brandon.bolsatrabajo.auth.dto;

import co.brandon.bolsatrabajo.auth.domain.AccountStatus;

public record AccountResponse(String fullName, String phone, boolean phoneVerified, AccountStatus status) {}
