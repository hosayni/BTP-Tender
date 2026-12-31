import Keycloak from "keycloak-js";

export const KEYCLOAK_URL = import.meta.env.VITE_KEYCLOAK_URL ?? "http://localhost:8180";
export const KEYCLOAK_REALM = import.meta.env.VITE_KEYCLOAK_REALM ?? "btp-tender";
export const KEYCLOAK_CLIENT_ID = import.meta.env.VITE_KEYCLOAK_CLIENT_ID ?? "btptender-frontend";

export const keycloak = new Keycloak({
  url: KEYCLOAK_URL,
  realm: KEYCLOAK_REALM,
  clientId: KEYCLOAK_CLIENT_ID,
});

export function getKeycloakToken(): string | null {
  return keycloak.token ?? null;
}
