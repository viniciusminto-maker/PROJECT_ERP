package com.projecterp.ponto.services.tenants;

import com.fasterxml.jackson.annotation.JsonAlias;
import java.util.List;

/**
 * What the suspension of a tenant turned off, stored with the activation request (bases_ativacoes_api) so the
 * reactivation turns back on exactly that. Rows written before this record used Portuguese keys ("usuarios",
 * "aparelhos"): the aliases keep reading them, so tenants already suspended still reactivate their users and devices.
 *
 * @param users logins of the users turned off (never the masters)
 * @param devices ids of the devices turned off
 * @param tenant the tenant row itself was turned off
 */
record TurnedOff(
        @JsonAlias("usuarios") List<String> users, @JsonAlias("aparelhos") List<Integer> devices, boolean tenant) {
    static final TurnedOff NOTHING = new TurnedOff(List.of(), List.of(), false);

    TurnedOff {
        users = users == null ? List.of() : List.copyOf(users);
        devices = devices == null ? List.of() : List.copyOf(devices);
    }
}
