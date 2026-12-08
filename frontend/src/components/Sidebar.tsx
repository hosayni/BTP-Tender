import {
  Bell,
  BrainCircuit,
  Building2,
  CheckSquare,
  FileText,
  GitCompareArrows,
  HardHat,
  LayoutDashboard,
} from "lucide-react";
import { NavLink } from "react-router-dom";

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

      <div className="border-t border-slate-800 px-6 py-4 text-xs text-slate-400">
        Monorepo PFA • Phase 5
      </div>
    </aside>
  );
}
