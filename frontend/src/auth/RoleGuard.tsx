import { Loader2, LogIn, ShieldAlert } from "lucide-react";
import type { ReactNode } from "react";
import type { RoleUtilisateur } from "../types/entreprise";
import { useAuth } from "./AuthContext";

interface RoleGuardProps {
  allowedRoles?: RoleUtilisateur[];
  children: ReactNode;
}

export function RoleGuard({ allowedRoles, children }: RoleGuardProps) {
  const { authenticated, initialized, authError, roles, login } = useAuth();

  if (!initialized) {
    return (
      <div className="flex min-h-[320px] items-center justify-center rounded-xl border border-slate-200 bg-white p-8 text-slate-600 shadow-sm">
        <Loader2 className="mr-3 h-5 w-5 animate-spin text-amber-500" />
        <span className="text-sm font-medium">
          Vérification de la session Keycloak...
        </span>
      </div>
    );
  }

  if (!authenticated) {
    return (
      <div className="mx-auto max-w-lg rounded-xl border border-slate-200 bg-white p-8 text-center shadow-sm">
        <div className="mx-auto mb-4 flex h-12 w-12 items-center justify-center rounded-full bg-amber-100 text-amber-600">
          <LogIn className="h-6 w-6" />
        </div>
        <h2 className="text-lg font-semibold text-slate-900">
          Authentification requise
        </h2>
        <p className="mt-2 text-sm text-slate-600">
          Connectez-vous avec votre compte Keycloak pour accéder à cette section.
        </p>
        {authError && (
          <p className="mt-3 rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-800">
            {authError}
          </p>
        )}
        <button
          type="button"
          onClick={() => void login()}
          className="mt-5 inline-flex items-center gap-2 rounded-lg bg-amber-500 px-4 py-2 text-sm font-semibold text-slate-950 transition-colors hover:bg-amber-400"
        >
          <LogIn className="h-4 w-4" />
          Se connecter
        </button>
      </div>
    );
  }

  if (allowedRoles && allowedRoles.length > 0) {
    const hasAllowedRole = roles.some((role) => allowedRoles.includes(role));
    if (!hasAllowedRole) {
      return (
        <div className="mx-auto max-w-lg rounded-xl border border-red-200 bg-white p-8 text-center shadow-sm">
          <div className="mx-auto mb-4 flex h-12 w-12 items-center justify-center rounded-full bg-red-100 text-red-600">
            <ShieldAlert className="h-6 w-6" />
          </div>
          <h2 className="text-lg font-semibold text-slate-900">
            Accès restreint (403)
          </h2>
          <p className="mt-2 text-sm text-slate-600">
            Votre rôle actuel ne vous autorise pas à consulter cette page.
          </p>
          <p className="mt-3 text-xs text-slate-500">
            Rôles requis : {allowedRoles.join(", ")}
          </p>
          {roles.length > 0 && (
            <p className="mt-1 text-xs text-slate-500">
              Vos rôles : {roles.join(", ")}
            </p>
          )}
        </div>
      );
    }
  }

  return <>{children}</>;
}
