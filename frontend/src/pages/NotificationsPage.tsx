import { useCallback, useEffect, useState } from "react";
import {
  AlertCircle,
  AlertTriangle,
  Bell,
  CalendarClock,
  CheckCheck,
  FileWarning,
  RefreshCw,
} from "lucide-react";
import { fetchEntreprises } from "../services/entrepriseApi";
import {
  fetchNotifications,
  marquerNotificationLue,
  verifierAlertesMaintenant,
} from "../services/notificationApi";
import type { Entreprise } from "../types/entreprise";
import type { NotificationItem, TypeNotification } from "../types/notification";

type FilterMode = "TOUTES" | "NON_LUES" | "CRITIQUES";

function typeLabel(type: TypeNotification): string {
  switch (type) {
    case "ECHEANCE_AO":
      return "Échéance AO";
    case "EXPIRATION_DOCUMENT":
      return "Expiration document";
    case "NOUVEL_AO":
      return "Nouvel AO";
  }
}

function typeIcon(type: TypeNotification) {
  switch (type) {
    case "ECHEANCE_AO":
      return <CalendarClock className="h-5 w-5 text-amber-600" />;
    case "EXPIRATION_DOCUMENT":
      return <FileWarning className="h-5 w-5 text-red-600" />;
    case "NOUVEL_AO":
      return <Bell className="h-5 w-5 text-sky-600" />;
  }
}

export function NotificationsPage() {
  const [entreprises, setEntreprises] = useState<Entreprise[]>([]);
  const [selectedEntrepriseId, setSelectedEntrepriseId] = useState<number | null>(null);
  const [notifications, setNotifications] = useState<NotificationItem[]>([]);
  const [filterMode, setFilterMode] = useState<FilterMode>("TOUTES");

  const [loadingInit, setLoadingInit] = useState(true);
  const [loadingList, setLoadingList] = useState(false);
  const [checkingAlerts, setCheckingAlerts] = useState(false);
  const [infoMessage, setInfoMessage] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadNotifications = useCallback(async (entrepriseId: number) => {
    setLoadingList(true);
    setError(null);
    try {
      const data = await fetchNotifications(entrepriseId);
      setNotifications(data);
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Impossible de charger les notifications."
      );
    } finally {
      setLoadingList(false);
    }
  }, []);

  useEffect(() => {
    let active = true;
    async function init() {
      setLoadingInit(true);
      setError(null);
      try {
        const ents = await fetchEntreprises();
        if (!active) return;
        setEntreprises(ents);
        if (ents.length > 0) {
          setSelectedEntrepriseId(ents[0].id);
        }
      } catch (err) {
        if (!active) return;
        setError(
          err instanceof Error
            ? err.message
            : "Impossible de charger les entreprises."
        );
      } finally {
        if (active) setLoadingInit(false);
      }
    }
    void init();
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (selectedEntrepriseId != null) {
      void loadNotifications(selectedEntrepriseId);
    }
  }, [selectedEntrepriseId, loadNotifications]);

  const handleMarkRead = async (id: number) => {
    setError(null);
    try {
      const updated = await marquerNotificationLue(id);
      setNotifications((prev) =>
        prev.map((item) => (item.id === updated.id ? updated : item))
      );
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Impossible de marquer la notification comme lue."
      );
    }
  };

  const handleVerifyAlerts = async () => {
    setCheckingAlerts(true);
    setError(null);
    setInfoMessage(null);
    try {
      const result = await verifierAlertesMaintenant();
      setInfoMessage(
        `${result.notificationsCreees} nouvelle(s) alerte(s) générée(s).`
      );
      if (selectedEntrepriseId != null) {
        await loadNotifications(selectedEntrepriseId);
      }
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Impossible de vérifier les alertes."
      );
    } finally {
      setCheckingAlerts(false);
    }
  };

  const filtered = notifications.filter((item) => {
    if (filterMode === "NON_LUES") return !item.lue;
    if (filterMode === "CRITIQUES") return item.critique;
    return true;
  });

  const unreadCount = notifications.filter((n) => !n.lue).length;
  const criticalCount = notifications.filter((n) => n.critique).length;

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Notifications</h1>
          <p className="mt-1 text-sm text-slate-600">
            Alertes d'échéances AO (≤ 7 jours) et d'expiration de documents (≤ 15 jours).
          </p>
        </div>

        <button
          type="button"
          disabled={checkingAlerts}
          onClick={() => void handleVerifyAlerts()}
          className="inline-flex items-center gap-2 rounded-lg bg-amber-500 px-4 py-2 text-sm font-semibold text-slate-950 transition hover:bg-amber-400 disabled:opacity-50"
        >
          <RefreshCw
            className={`h-4 w-4 ${checkingAlerts ? "animate-spin" : ""}`}
          />
          <span>
            {checkingAlerts
              ? "Vérification..."
              : "Vérifier les alertes maintenant"}
          </span>
        </button>
      </div>

      {infoMessage && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
          {infoMessage}
        </div>
      )}

      {error && (
        <div className="flex items-start gap-2 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      <section className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
        <div className="flex flex-wrap items-center gap-2">
          {(
            [
              { id: "TOUTES", label: `Toutes (${notifications.length})` },
              { id: "NON_LUES", label: `Non lues (${unreadCount})` },
              { id: "CRITIQUES", label: `Critiques (${criticalCount})` },
            ] as const
          ).map((tab) => (
            <button
              key={tab.id}
              type="button"
              onClick={() => setFilterMode(tab.id)}
              className={`rounded-lg px-3.5 py-1.5 text-sm font-medium transition ${
                filterMode === tab.id
                  ? "bg-slate-900 text-white"
                  : "bg-slate-100 text-slate-700 hover:bg-slate-200"
              }`}
            >
              {tab.label}
            </button>
          ))}
        </div>

        <select
          value={selectedEntrepriseId ?? ""}
          onChange={(e) =>
            setSelectedEntrepriseId(
              e.target.value ? Number(e.target.value) : null
            )
          }
          disabled={entreprises.length === 0}
          className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
        >
          {entreprises.length === 0 ? (
            <option value="">Aucune entreprise accessible</option>
          ) : (
            entreprises.map((ent) => (
              <option key={ent.id} value={ent.id}>
                {ent.raisonSociale}
              </option>
            ))
          )}
        </select>
      </section>

      {loadingInit || loadingList ? (
        <div className="rounded-2xl border border-slate-200 bg-white p-10 text-center text-sm text-slate-500">
          Chargement des notifications...
        </div>
      ) : filtered.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-10 text-center">
          <Bell className="mx-auto h-10 w-10 text-slate-400" />
          <h2 className="mt-3 text-base font-semibold text-slate-900">
            Aucune notification à afficher
          </h2>
          <p className="mt-1 text-sm text-slate-500">
            Cliquez sur « Vérifier les alertes maintenant » pour analyser les échéances et documents.
          </p>
        </div>
      ) : (
        <div className="space-y-3">
          {filtered.map((notif) => (
            <article
              key={notif.id}
              className={`rounded-2xl border p-4 shadow-sm transition ${
                notif.critique && !notif.lue
                  ? "border-red-300 bg-red-50/40"
                  : notif.lue
                  ? "border-slate-200 bg-slate-50/60"
                  : "border-slate-200 bg-white"
              }`}
            >
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div className="flex items-start gap-3">
                  <div className="mt-0.5 shrink-0">{typeIcon(notif.type)}</div>
                  <div className="space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="rounded-md bg-slate-100 px-2 py-0.5 text-xs font-semibold text-slate-800">
                        {typeLabel(notif.type)}
                      </span>
                      {notif.critique && (
                        <span className="inline-flex items-center gap-1 rounded-full bg-red-100 px-2 py-0.5 text-xs font-semibold text-red-800">
                          <AlertTriangle className="h-3 w-3" />
                          Critique
                        </span>
                      )}
                      {!notif.lue && (
                        <span className="rounded-full bg-amber-100 px-2 py-0.5 text-xs font-semibold text-amber-800">
                          Non lue
                        </span>
                      )}
                    </div>
                    <p
                      className={`text-sm ${
                        notif.lue
                          ? "text-slate-600"
                          : "font-medium text-slate-900"
                      }`}
                    >
                      {notif.message}
                    </p>
                    <p className="text-xs text-slate-500">
                      {new Date(notif.dateEnvoi).toLocaleString("fr-MA", {
                        dateStyle: "medium",
                        timeStyle: "short",
                      })}
                    </p>
                  </div>
                </div>

                {!notif.lue && (
                  <button
                    type="button"
                    onClick={() => void handleMarkRead(notif.id)}
                    className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 transition hover:bg-slate-100"
                  >
                    <CheckCheck className="h-3.5 w-3.5" />
                    <span>Marquer comme lue</span>
                  </button>
                )}
              </div>
            </article>
          ))}
        </div>
      )}
    </div>
  );
}
