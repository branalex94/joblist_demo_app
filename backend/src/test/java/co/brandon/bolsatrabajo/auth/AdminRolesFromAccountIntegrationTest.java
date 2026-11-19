package co.brandon.bolsatrabajo.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import co.brandon.bolsatrabajo.ApiContractIntegrationTest;

/**
 * Las rutas {@code /api/admin/**} deciden con los roles que la cuenta tiene en la base de datos al momento de la
 * petición, no con los que trae el token de acceso: quitar o dar un rol surte efecto en la siguiente petición con
 * el mismo token.
 */
class AdminRolesFromAccountIntegrationTest extends ApiContractIntegrationTest {
    private static final String ADMIN_ROUTE = "/api/admin/accounts";

    private void grant(String phone, String role) {
        jdbc.update("insert into account_roles (account_id, role) select id, ? from user_accounts where phone = ?",
                role, phone);
    }

    private void revoke(String phone, String role) {
        jdbc.update("delete from account_roles where role = ? and account_id = (select id from user_accounts "
                + "where phone = ?)", role, phone);
    }

    @Test
    void aRoleRemovedFromTheAccountIsForbiddenOnTheNextRequestWithTheSameToken() throws Exception {
        String phone = verifiedAccount();
        grant(phone, "ADMIN");
        String token = tokenOf(phone);
        send(get(ADMIN_ROUTE), token).andExpect(status().isOk());

        revoke(phone, "ADMIN");

        expectError(send(get(ADMIN_ROUTE), token), 403, "ACCESS_DENIED", ADMIN_ROUTE);
    }

    @Test
    void aRoleGrantedAfterTheTokenWasIssuedIsHonoredWithTheSameToken() throws Exception {
        String phone = verifiedAccount();
        String token = tokenOf(phone);
        expectError(send(get(ADMIN_ROUTE), token), 403, "ACCESS_DENIED", ADMIN_ROUTE);

        grant(phone, "MODERATOR");

        send(get(ADMIN_ROUTE), token).andExpect(status().isOk());
    }

    @Test
    void anAccountThatIsNoLongerActiveIs401OnAdminRoutes() throws Exception {
        String phone = verifiedAccount();
        grant(phone, "ADMIN");
        String token = tokenOf(phone);
        jdbc.update("update user_accounts set status = 'INACTIVE' where phone = ?", phone);

        expectError(send(get(ADMIN_ROUTE), token), 401, "UNAUTHENTICATED", ADMIN_ROUTE);
    }

    @Test
    void withoutTokenAdminRoutesAre401() throws Exception {
        expectError(send(get(ADMIN_ROUTE), null), 401, "UNAUTHENTICATED", ADMIN_ROUTE);
    }
}
