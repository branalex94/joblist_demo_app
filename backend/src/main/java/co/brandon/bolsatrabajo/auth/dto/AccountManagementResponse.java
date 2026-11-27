package co.brandon.bolsatrabajo.auth.dto;

import java.time.Instant;
import java.util.List;

import co.brandon.bolsatrabajo.auth.domain.AccountStatus;

public record AccountManagementResponse(long id, String fullName, String phone, boolean phoneVerified,
        AccountStatus status, List<String> roles, Instant suspendedUntil, String suspensionReason, long warningCount) {}
