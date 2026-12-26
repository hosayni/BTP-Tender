import {
  Bell,
  BrainCircuit,
  Building2,
  CheckSquare,
  FileText,
  GitCompareArrows,
  HardHat,
  LayoutDashboard,
  LogIn,
  LogOut,
  UserCircle2,
} from "lucide-react";
import { NavLink } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";
import type { RoleUtilisateur } from "../types/entreprise";

const ROLE_LABELS: Record<RoleUtilisateur, string> = {
  ADMIN_PLATEFORME: "Admin Plateforme",
  ADMIN_ENTREPRISE: "Admin Entreprise",
  RESP_MARCHES: "Resp. Marchés",
  RESP_TECHNIQUE: "Resp. Technique",
  RESP_ADMIN_FINANCIER: "Resp. Admin & Fin.",
};

const navItems = [
  { to: "/", label: "Dashboard", icon: LayoutDashboard },
  { to: "/entreprise", label: "Profil Entreprise", icon: Building2 },
  { to: "/appels-offres", label: "Appels d'Offres", icon: FileText },
  { to: "/analyse-ia", label: "Analyse IA", icon: BrainCircuit },
  { to: "/matching", label: "Matching", icon: GitCompareArrows },
  { to: "/checklist", label: "Checklist", icon: CheckSquare },
  { to: "/notifications", label: "Notifications", icon: Bell },
];

export function Sidebar() {
  const { authenticated, username, roles, authError, login, logout } = useAuth();
  const primaryRole = roles[0] ?? null;

  return (
    <aside className="flex w-64 shrink-0 flex-col bg-slate-900 text-slate-100">
      <div className="flex items-center gap-3 border-b border-slate-800 px-6 py-5">
        <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-amber-500 text-slate-950">
          <HardHat className="h-6 w-6" />
        </div>
        <div>
          <span className="block text-lg font-bold tracking-tight text-white">
            BTP-Tender
          </span>
          <span className="block text-xs text-slate-400">
            Appels d'offres Maroc
          </span>
        </div>
      </div>

      <nav className="flex-1 space-y-1 px-3 py-4">
        {navItems.map(({ to, label, icon: Icon }) => (
          <NavLink
            key={to}
            to={to}
            end={to === "/"}
            className={({ isActive }) =>
              `flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition-colors ${
                isActive
                  ? "bg-amber-500 text-slate-950"
                  : "text-slate-300 hover:bg-slate-800 hover:text-white"
              }`
            }
          >
            <Icon className="h-4 w-4 shrink-0" />
            <span>{label}</span>
          </NavLink>
        ))}
      </nav>

      <div className="space-y-3 border-t border-slate-800 px-4 py-4">
        {authenticated ? (
          <div className="flex items-center gap-2.5">
            <UserCircle2 className="h-8 w-8 shrink-0 text-amber-400" />
            <div className="min-w-0 flex-1">
              <p className="truncate text-sm font-medium text-white">
                {username ?? "Utilisateur"}
              </p>
              {primaryRole && (
                <span className="mt-0.5 inline-block rounded-full bg-amber-500/20 px-2 py-0.5 text-[11px] font-medium text-amber-300">
                  {ROLE_LABELS[primaryRole]}
                </span>
              )}
            </div>
          </div>
        ) : (
          <div className="text-xs text-slate-400">
            <p className="font-medium text-slate-300">Session non connectée</p>
            {authError && (
              <p className="mt-1 text-[11px] text-amber-300/90">
                Keycloak indisponible
              </p>
            )}
          </div>
        )}

        <button
          type="button"
          onClick={() => void (authenticated ? logout() : login())}
          className={`flex w-full items-center justify-center gap-2 rounded-lg px-3 py-2 text-xs font-semibold transition-colors ${
            authenticated
              ? "bg-slate-800 text-slate-200 hover:bg-slate-700 hover:text-white"
              : "bg-amber-500 text-slate-950 hover:bg-amber-400"
          }`}
        >
          {authenticated ? (
            <>
              <LogOut className="h-3.5 w-3.5" />
              <span>Se déconnecter</span>
            </>
          ) : (
            <>
              <LogIn className="h-3.5 w-3.5" />
              <span>Se connecter</span>
            </>
          )}
        </button>
      </div>
    </aside>
  );
}
