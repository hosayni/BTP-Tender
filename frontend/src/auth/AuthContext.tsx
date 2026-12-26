import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import { registerAuthTokenProvider } from "../services/entrepriseApi";
import type { RoleUtilisateur } from "../types/entreprise";
import { KEYCLOAK_CLIENT_ID, keycloak } from "./keycloak";

const VALID_ROLES: ReadonlySet<string> = new Set<RoleUtilisateur>([
  "ADMIN_PLATEFORME",
  "ADMIN_ENTREPRISE",
  "RESP_MARCHES",
  "RESP_TECHNIQUE",
  "RESP_ADMIN_FINANCIER",
]);

let initPromise: Promise<boolean> | null = null;

function initKeycloakOnce(): Promise<boolean> {
  if (!initPromise) {
    initPromise = keycloak.init({
      onLoad: "check-sso",
      pkceMethod: "S256",
      checkLoginIframe: false,
    });
  }
  return initPromise;
}

function extractRoles(): RoleUtilisateur[] {
  const collected = new Set<RoleUtilisateur>();
  const realmRoles = keycloak.tokenParsed?.realm_access?.roles ?? [];
  for (const role of realmRoles) {
    if (VALID_ROLES.has(role)) {
      collected.add(role as RoleUtilisateur);
    }
  }
  const clientRoles =
    keycloak.tokenParsed?.resource_access?.[KEYCLOAK_CLIENT_ID]?.roles ?? [];
  for (const role of clientRoles) {
    if (VALID_ROLES.has(role)) {
      collected.add(role as RoleUtilisateur);
    }
  }
  return Array.from(collected);
}

function extractUsername(): string | null {
  const parsed = keycloak.tokenParsed as
    | { preferred_username?: string; name?: string; email?: string }
    | undefined;
  return parsed?.preferred_username ?? parsed?.name ?? parsed?.email ?? null;
}

export interface AuthContextValue {
  authenticated: boolean;
  initialized: boolean;
  authError: string | null;
  token: string | null;
  username: string | null;
  roles: RoleUtilisateur[];
  login: () => Promise<void>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [authenticated, setAuthenticated] = useState(false);
  const [initialized, setInitialized] = useState(false);
  const [authError, setAuthError] = useState<string | null>(null);
  const [token, setToken] = useState<string | null>(null);
  const [username, setUsername] = useState<string | null>(null);
  const [roles, setRoles] = useState<RoleUtilisateur[]>([]);

  const syncFromKeycloak = useCallback((isAuthenticated: boolean) => {
    setAuthenticated(isAuthenticated);
    setToken(isAuthenticated ? (keycloak.token ?? null) : null);
    setUsername(isAuthenticated ? extractUsername() : null);
    setRoles(isAuthenticated ? extractRoles() : []);
  }, []);

  useEffect(() => {
    let active = true;
    registerAuthTokenProvider(() => keycloak.token ?? null);

    keycloak.onAuthSuccess = () => {
      if (active) {
        syncFromKeycloak(true);
      }
    };
    keycloak.onAuthRefreshSuccess = () => {
      if (active) {
        syncFromKeycloak(Boolean(keycloak.authenticated));
      }
    };
    keycloak.onAuthLogout = () => {
      if (active) {
        syncFromKeycloak(false);
      }
    };
    keycloak.onTokenExpired = () => {
      void keycloak
        .updateToken(30)
        .then(() => {
          if (active) {
            syncFromKeycloak(Boolean(keycloak.authenticated));
          }
        })
        .catch(() => {
          if (active) {
            syncFromKeycloak(false);
          }
        });
    };

    void initKeycloakOnce()
      .then((isAuth) => {
        if (!active) {
          return;
        }
        setAuthError(null);
        syncFromKeycloak(isAuth);
        setInitialized(true);
      })
      .catch(() => {
        if (!active) {
          return;
        }
        setAuthError(
          "Serveur Keycloak injoignable. Démarrez l'infrastructure pour vous authentifier."
        );
        syncFromKeycloak(false);
        setInitialized(true);
      });

    const refreshInterval = window.setInterval(() => {
      if (!keycloak.authenticated) {
        return;
      }
      void keycloak
        .updateToken(30)
        .then((refreshed) => {
          if (refreshed && active) {
            syncFromKeycloak(true);
          }
        })
        .catch(() => {
          if (active) {
            syncFromKeycloak(false);
          }
        });
    }, 30_000);

    return () => {
      active = false;
      window.clearInterval(refreshInterval);
    };
  }, [syncFromKeycloak]);

  const login = useCallback(async () => {
    await keycloak.login({ redirectUri: window.location.href });
  }, []);

  const logout = useCallback(async () => {
    await keycloak.logout({ redirectUri: `${window.location.origin}/` });
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      authenticated,
      initialized,
      authError,
      token,
      username,
      roles,
      login,
      logout,
    }),
    [authenticated, initialized, authError, token, username, roles, login, logout]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error("useAuth doit être utilisé à l'intérieur d'un AuthProvider.");
  }
  return ctx;
}
