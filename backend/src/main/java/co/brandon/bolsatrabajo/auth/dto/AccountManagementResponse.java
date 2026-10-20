package co.brandon.bolsatrabajo.auth.dto;
import java.time.Instant;
import java.util.Set;
import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
public record AccountManagementResponse(long id,String fullName,String phone,boolean phoneVerified,AccountStatus status,Set<AccountRole> roles,Instant suspendedUntil,String suspensionReason) {}
