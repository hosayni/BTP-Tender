import { useCallback, useEffect, useState } from "react";
import {
  AlertCircle,
  ArrowRight,
  Bell,
  BrainCircuit,
  Calendar,
  CheckSquare,
  FileCheck2,
  FileText,
  GitCompareArrows,
  RefreshCw,
} from "lucide-react";
import { Link } from "react-router-dom";
import { fetchAppelsOffres } from "../services/appelOffreApi";
import {
  fetchDocumentsEntreprise,
  fetchEntreprises,
} from "../services/entrepriseApi";
import { fetchMatchingHistory } from "../services/matchingApi";
import { fetchNotifications } from "../services/notificationApi";
import type { AppelOffre } from "../types/appelOffre";

interface DashboardStats {
  aoOuverts: number;
  docsValides: number;
  docsExpires: number;
  bestMatchingScore: number | null;
  alertesNonLues: number;
}

export function DashboardPage() {
  const [stats, setStats] = useState<DashboardStats>({
    aoOuverts: 0,
    docsValides: 0,
    docsExpires: 0,
    bestMatchingScore: null,
    alertesNonLues: 0,
  });
  const [upcomingAos, setUpcomingAos] = useState<AppelOffre[]>([]);
  const [loading, setLoading] = useState(true);
  const [warning, setWarning] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadDashboard = useCallback(async () => {
    setLoading(true);
    setError(null);
    setWarning(null);

    try {
      const [aoResult, entResult] = await Promise.allSettled([
        fetchAppelsOffres({ ouvertUniquement: true }),
        fetchEntreprises(),
      ]);

      let aoOuverts = 0;
      let upcoming: AppelOffre[] = [];
      if (aoResult.status === "fulfilled") {
        aoOuverts = aoResult.value.length;
        upcoming = [...aoResult.value]
          .sort(
            (a, b) =>
              new Date(a.dateLimite).getTime() - new Date(b.dateLimite).getTime()
          )
          .slice(0, 5);
      } else {
        setError(
          aoResult.reason instanceof Error
            ? aoResult.reason.message
            : "Impossible de charger les appels d'offres."
        );
      }

      let docsValides = 0;
      let docsExpires = 0;
      let bestMatchingScore: number | null = null;
      let alertesNonLues = 0;

      if (entResult.status === "fulfilled" && entResult.value.length > 0) {
        const entrepriseId = entResult.value[0].id;
        const [docsRes, matchingRes, notifRes] = await Promise.allSettled([
          fetchDocumentsEntreprise(entrepriseId),
          fetchMatchingHistory(entrepriseId),
          fetchNotifications(entrepriseId),
        ]);

        if (docsRes.status === "fulfilled") {
          const today = new Date();
          today.setHours(0, 0, 0, 0);
          for (const doc of docsRes.value) {
            const isExpired =
              doc.statut === "EXPIRE" ||
              (doc.dateExpiration != null &&
                new Date(doc.dateExpiration) < today);
            if (isExpired) {
              docsExpires++;
            } else if (doc.statut === "VALIDE") {
              docsValides++;
            }
          }
        }

        if (matchingRes.status === "fulfilled" && matchingRes.value.length > 0) {
          bestMatchingScore = Math.max(
            ...matchingRes.value.map((m) => m.scoreCompatibilite)
          );
        }

        if (notifRes.status === "fulfilled") {
          alertesNonLues = notifRes.value.filter((n) => !n.lue).length;
        }
      } else if (entResult.status === "rejected") {
        setWarning(
          "Connectez-vous via Keycloak pour afficher les indicateurs privés de votre entreprise (documents, matching, alertes)."
        );
      }

      setStats({
        aoOuverts,
        docsValides,
        docsExpires,
        bestMatchingScore,
        alertesNonLues,
      });
      setUpcomingAos(upcoming);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadDashboard();
  }, [loadDashboard]);

  const formatDate = (isoDate: string) => {
    const parsed = new Date(isoDate);
    if (Number.isNaN(parsed.getTime())) {
      return isoDate;
    }
    return parsed.toLocaleString("fr-MA", {
      dateStyle: "medium",
      timeStyle: "short",
    });
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">
            Dashboard BTP-Tender
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Vue d'ensemble des appels d'offres suivis, scores de matching et échéances à venir.
          </p>
        </div>

        <button
          type="button"
          onClick={() => void loadDashboard()}
          className="inline-flex items-center gap-2 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-sm font-medium text-slate-700 transition hover:bg-slate-50"
        >
          <RefreshCw className="h-4 w-4" />
          <span>Actualiser</span>
        </button>
      </div>

      {error && (
        <div className="flex items-start gap-2 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {warning && (
        <div className="flex items-start gap-2 rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-800">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{warning}</span>
        </div>
      )}

      {loading ? (
        <div className="rounded-2xl border border-slate-200 bg-white p-10 text-center text-sm text-slate-500">
          Chargement du tableau de bord...
        </div>
      ) : (
        <>
          <section className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                  AO ouverts
                </span>
                <FileText className="h-5 w-5 text-amber-500" />
              </div>
              <p className="mt-3 text-3xl font-bold text-slate-900">
                {stats.aoOuverts}
              </p>
              <p className="mt-1 text-xs text-slate-500">
                Appels d'offres en cours de dépôt
              </p>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Documents valides
                </span>
                <FileCheck2 className="h-5 w-5 text-emerald-500" />
              </div>
              <p className="mt-3 text-3xl font-bold text-slate-900">
                {stats.docsValides}
                <span className="ml-2 text-base font-medium text-red-600">
                  / {stats.docsExpires} expiré(s)
                </span>
              </p>
              <p className="mt-1 text-xs text-slate-500">
                Conformité administrative entreprise
              </p>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Meilleur matching
                </span>
                <GitCompareArrows className="h-5 w-5 text-sky-500" />
              </div>
              <p className="mt-3 text-3xl font-bold text-slate-900">
                {stats.bestMatchingScore != null
                  ? `${stats.bestMatchingScore}%`
                  : "—"}
              </p>
              <p className="mt-1 text-xs text-slate-500">
                Score maximal sur vos analyses
              </p>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Alertes non lues
                </span>
                <Bell className="h-5 w-5 text-red-500" />
              </div>
              <p className="mt-3 text-3xl font-bold text-slate-900">
                {stats.alertesNonLues}
              </p>
              <p className="mt-1 text-xs text-slate-500">
                Échéances & expirations à traiter
              </p>
            </div>
          </section>

          <section className="grid grid-cols-1 gap-6 lg:grid-cols-3">
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm lg:col-span-2">
              <div className="mb-4 flex items-center justify-between">
                <h2 className="flex items-center gap-2 text-base font-bold text-slate-900">
                  <Calendar className="h-4 w-4 text-amber-600" />
                  <span>5 prochaines échéances AO</span>
                </h2>
                <Link
                  to="/appels-offres"
                  className="inline-flex items-center gap-1 text-xs font-semibold text-amber-700 hover:text-amber-800"
                >
                  <span>Voir tout</span>
                  <ArrowRight className="h-3.5 w-3.5" />
                </Link>
              </div>

              {upcomingAos.length === 0 ? (
                <p className="py-6 text-center text-sm text-slate-500">
                  Aucun appel d'offres ouvert pour le moment.
                </p>
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead className="border-b border-slate-200 text-xs uppercase text-slate-500">
                      <tr>
                        <th className="py-2 pr-3">Référence</th>
                        <th className="py-2 pr-3">Objet</th>
                        <th className="py-2 pr-3">Ville</th>
                        <th className="py-2">Date limite</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {upcomingAos.map((ao) => (
                        <tr key={ao.id} className="hover:bg-slate-50">
                          <td className="whitespace-nowrap py-2.5 pr-3 font-mono text-xs font-semibold text-slate-800">
                            {ao.reference}
                          </td>
                          <td className="max-w-xs truncate py-2.5 pr-3 text-slate-900">
                            {ao.objet}
                          </td>
                          <td className="whitespace-nowrap py-2.5 pr-3 text-xs text-slate-600">
                            {ao.localisation}
                          </td>
                          <td className="whitespace-nowrap py-2.5 text-xs font-medium text-slate-700">
                            {formatDate(ao.dateLimite)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <h2 className="mb-4 text-base font-bold text-slate-900">
                Raccourcis rapides
              </h2>
              <div className="space-y-2.5">
                {[
                  {
                    to: "/appels-offres",
                    label: "Veille AO",
                    desc: "Rechercher et importer des marchés",
                    icon: FileText,
                  },
                  {
                    to: "/analyse-ia",
                    label: "Analyse IA",
                    desc: "Extraction OCR et clauses CPS",
                    icon: BrainCircuit,
                  },
                  {
                    to: "/matching",
                    label: "Matching",
                    desc: "Évaluer votre compatibilité",
                    icon: GitCompareArrows,
                  },
                  {
                    to: "/checklist",
                    label: "Checklist",
                    desc: "Préparer les pièces de soumission",
                    icon: CheckSquare,
                  },
                ].map(({ to, label, desc, icon: Icon }) => (
                  <Link
                    key={to}
                    to={to}
                    className="flex items-center justify-between rounded-xl border border-slate-200 p-3 transition hover:border-amber-400 hover:bg-amber-50/50"
                  >
                    <div className="flex items-center gap-3">
                      <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-slate-100 text-slate-700">
                        <Icon className="h-4 w-4" />
                      </div>
                      <div>
                        <p className="text-sm font-semibold text-slate-900">
                          {label}
                        </p>
                        <p className="text-xs text-slate-500">{desc}</p>
                      </div>
                    </div>
                    <ArrowRight className="h-4 w-4 text-slate-400" />
                  </Link>
                ))}
              </div>
            </div>
          </section>
        </>
      )}
    </div>
  );
}
