import { useCallback, useEffect, useState, type FormEvent } from "react";
import {
  AlertCircle,
  CheckCircle2,
  CheckSquare,
  ClipboardPlus,
  Clock,
  RefreshCw,
  XCircle,
} from "lucide-react";
import { fetchAppelsOffres } from "../services/appelOffreApi";
import {
  fetchChecklistsByEntreprise,
  genererChecklist,
  marquerPiecePrete,
} from "../services/checklistApi";
import { fetchEntreprises } from "../services/entrepriseApi";
import type { AppelOffre } from "../types/appelOffre";
import type {
  ChecklistDossier,
  StatutDossier,
  StatutItemChecklist,
} from "../types/checklist";
import type { Entreprise } from "../types/entreprise";

function itemBadgeClass(statut: StatutItemChecklist): string {
  switch (statut) {
    case "PRETE":
      return "bg-emerald-100 text-emerald-800";
    case "DISPONIBLE":
      return "bg-sky-100 text-sky-800";
    case "EXPIREE":
      return "bg-amber-100 text-amber-800";
    case "MANQUANTE":
      return "bg-red-100 text-red-800";
  }
}

function dossierBadgeClass(statut: StatutDossier): string {
  switch (statut) {
    case "PRET":
      return "bg-emerald-100 text-emerald-800";
    case "EN_COURS":
      return "bg-amber-100 text-amber-800";
    case "INCOMPLET":
      return "bg-red-100 text-red-800";
  }
}

function itemStatusIcon(statut: StatutItemChecklist) {
  switch (statut) {
    case "PRETE":
      return <CheckCircle2 className="h-4 w-4 text-emerald-600" />;
    case "DISPONIBLE":
      return <Clock className="h-4 w-4 text-sky-600" />;
    case "EXPIREE":
      return <AlertCircle className="h-4 w-4 text-amber-600" />;
    case "MANQUANTE":
      return <XCircle className="h-4 w-4 text-red-600" />;
  }
}

export function ChecklistPage() {
  const [entreprises, setEntreprises] = useState<Entreprise[]>([]);
  const [appelsOffres, setAppelsOffres] = useState<AppelOffre[]>([]);
  const [selectedEntrepriseId, setSelectedEntrepriseId] = useState<number | null>(null);
  const [selectedAoId, setSelectedAoId] = useState<number | null>(null);
  const [piecesText, setPiecesText] = useState(
    "Attestation fiscale\nAttestation CNSS\nCaution provisoire\nDossier administratif\nDossier technique"
  );

  const [checklists, setChecklists] = useState<ChecklistDossier[]>([]);
  const [activeChecklistId, setActiveChecklistId] = useState<number | null>(null);

  const [loadingInit, setLoadingInit] = useState(true);
  const [loadingList, setLoadingList] = useState(false);
  const [generating, setGenerating] = useState(false);
  const [updatingItemId, setUpdatingItemId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadChecklists = useCallback(async (entrepriseId: number) => {
    setLoadingList(true);
    setError(null);
    try {
      const list = await fetchChecklistsByEntreprise(entrepriseId);
      setChecklists(list);
      setActiveChecklistId((prev) =>
        prev != null && list.some((c) => c.id === prev)
          ? prev
          : list[0]?.id ?? null
      );
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Impossible de charger les checklists."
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
        const [entsResult, aosResult] = await Promise.allSettled([
          fetchEntreprises(),
          fetchAppelsOffres(),
        ]);
        if (!active) return;

        if (aosResult.status === "fulfilled") {
          setAppelsOffres(aosResult.value);
          if (aosResult.value.length > 0) {
            setSelectedAoId(aosResult.value[0].id);
          }
        }
        if (entsResult.status === "fulfilled") {
          setEntreprises(entsResult.value);
          if (entsResult.value.length > 0) {
            setSelectedEntrepriseId(entsResult.value[0].id);
          }
        } else {
          setError(
            entsResult.reason instanceof Error
              ? entsResult.reason.message
              : "Impossible de charger les entreprises."
          );
        }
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
      void loadChecklists(selectedEntrepriseId);
    }
  }, [selectedEntrepriseId, loadChecklists]);

  const handleGenerate = async (e: FormEvent) => {
    e.preventDefault();
    if (selectedEntrepriseId == null || selectedAoId == null) return;

    setGenerating(true);
    setError(null);
    try {
      const pieces = piecesText
        .split(/\n|,/)
        .map((p) => p.trim())
        .filter((p) => p.length > 0);
      const created = await genererChecklist({
        entrepriseId: selectedEntrepriseId,
        appelOffreId: selectedAoId,
        piecesExigees: pieces.length > 0 ? pieces : undefined,
      });
      setChecklists((prev) => [created, ...prev]);
      setActiveChecklistId(created.id);
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Erreur lors de la génération de la checklist."
      );
    } finally {
      setGenerating(false);
    }
  };

  const handleMarkReady = async (checklistId: number, itemId: number) => {
    setUpdatingItemId(itemId);
    setError(null);
    try {
      const updated = await marquerPiecePrete(checklistId, itemId);
      setChecklists((prev) =>
        prev.map((c) => (c.id === updated.id ? updated : c))
      );
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Impossible de marquer la pièce comme prête."
      );
    } finally {
      setUpdatingItemId(null);
    }
  };

  const activeChecklist =
    checklists.find((c) => c.id === activeChecklistId) ?? null;

  const findAoLabel = (aoId: number) => {
    const ao = appelsOffres.find((item) => item.id === aoId);
    return ao ? `${ao.reference} — ${ao.objet}` : `Appel d'offres #${aoId}`;
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">
            Checklist de Soumission
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Vérifiez automatiquement vos pièces disponibles, expirées ou manquantes avant le dépôt.
          </p>
        </div>

        {selectedEntrepriseId != null && (
          <button
            type="button"
            onClick={() => void loadChecklists(selectedEntrepriseId)}
            className="inline-flex items-center gap-2 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-sm font-medium text-slate-700 transition hover:bg-slate-50"
          >
            <RefreshCw className="h-4 w-4" />
            <span>Actualiser</span>
          </button>
        )}
      </div>

      {error && (
        <div className="flex items-start gap-2 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {loadingInit ? (
        <div className="rounded-2xl border border-slate-200 bg-white p-10 text-center text-sm text-slate-500">
          Chargement des données...
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
          <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm lg:col-span-1">
            <div className="mb-4 flex items-center gap-2 text-sm font-semibold text-slate-900">
              <ClipboardPlus className="h-4 w-4 text-amber-600" />
              <span>Générer une checklist</span>
            </div>

            <form onSubmit={handleGenerate} className="space-y-4">
              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">
                  Entreprise
                </label>
                <select
                  value={selectedEntrepriseId ?? ""}
                  onChange={(e) =>
                    setSelectedEntrepriseId(
                      e.target.value ? Number(e.target.value) : null
                    )
                  }
                  disabled={entreprises.length === 0}
                  className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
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
              </div>

              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">
                  Appel d'offres
                </label>
                <select
                  value={selectedAoId ?? ""}
                  onChange={(e) =>
                    setSelectedAoId(
                      e.target.value ? Number(e.target.value) : null
                    )
                  }
                  disabled={appelsOffres.length === 0}
                  className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                >
                  {appelsOffres.length === 0 ? (
                    <option value="">Aucun appel d'offres disponible</option>
                  ) : (
                    appelsOffres.map((ao) => (
                      <option key={ao.id} value={ao.id}>
                        {ao.reference} — {ao.localisation}
                      </option>
                    ))
                  )}
                </select>
              </div>

              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">
                  Pièces exigées (une par ligne)
                </label>
                <textarea
                  rows={5}
                  value={piecesText}
                  onChange={(e) => setPiecesText(e.target.value)}
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>

              <button
                type="submit"
                disabled={
                  generating ||
                  selectedEntrepriseId == null ||
                  selectedAoId == null
                }
                className="w-full rounded-lg bg-amber-500 px-4 py-2.5 text-sm font-semibold text-slate-950 transition hover:bg-amber-400 disabled:opacity-50"
              >
                {generating ? "Génération..." : "Générer la checklist"}
              </button>
            </form>

            {checklists.length > 0 && (
              <div className="mt-6 border-t border-slate-100 pt-4">
                <h2 className="mb-2 text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Checklists existantes ({checklists.length})
                </h2>
                <div className="space-y-2">
                  {checklists.map((checklist) => (
                    <button
                      key={checklist.id}
                      type="button"
                      onClick={() => setActiveChecklistId(checklist.id)}
                      className={`w-full rounded-lg border px-3 py-2 text-left text-xs transition ${
                        checklist.id === activeChecklistId
                          ? "border-amber-500 bg-amber-50"
                          : "border-slate-200 hover:bg-slate-50"
                      }`}
                    >
                      <div className="flex items-center justify-between gap-2 font-semibold text-slate-900">
                        <span className="truncate">
                          AO #{checklist.appelOffreId}
                        </span>
                        <span>{checklist.tauxAvancement}%</span>
                      </div>
                      <span
                        className={`mt-1 inline-block rounded-full px-2 py-0.5 text-[10px] font-semibold ${dossierBadgeClass(
                          checklist.statutDossier
                        )}`}
                      >
                        {checklist.statutDossier}
                      </span>
                    </button>
                  ))}
                </div>
              </div>
            )}
          </section>

          <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm lg:col-span-2">
            {loadingList ? (
              <div className="py-12 text-center text-sm text-slate-500">
                Chargement des checklists...
              </div>
            ) : !activeChecklist ? (
              <div className="py-12 text-center">
                <CheckSquare className="mx-auto h-10 w-10 text-slate-400" />
                <h2 className="mt-3 text-base font-semibold text-slate-900">
                  Aucune checklist sélectionnée
                </h2>
                <p className="mt-1 text-sm text-slate-500">
                  Sélectionnez un appel d'offres et générez votre checklist de soumission.
                </p>
              </div>
            ) : (
              <div className="space-y-5">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <h2 className="text-lg font-bold text-slate-900">
                      {findAoLabel(activeChecklist.appelOffreId)}
                    </h2>
                    <p className="mt-1 text-xs text-slate-500">
                      Créée le{" "}
                      {new Date(activeChecklist.dateCreation).toLocaleString(
                        "fr-MA",
                        { dateStyle: "medium", timeStyle: "short" }
                      )}
                    </p>
                  </div>
                  <span
                    className={`rounded-full px-3 py-1 text-xs font-semibold ${dossierBadgeClass(
                      activeChecklist.statutDossier
                    )}`}
                  >
                    {activeChecklist.statutDossier}
                  </span>
                </div>

                <div>
                  <div className="mb-1.5 flex items-center justify-between text-sm">
                    <span className="font-medium text-slate-700">
                      Avancement du dossier
                    </span>
                    <span className="font-bold text-slate-900">
                      {activeChecklist.tauxAvancement}%
                    </span>
                  </div>
                  <div className="h-3 w-full overflow-hidden rounded-full bg-slate-200">
                    <div
                      className="h-full rounded-full bg-emerald-500 transition-all duration-300"
                      style={{ width: `${activeChecklist.tauxAvancement}%` }}
                    />
                  </div>
                </div>

                <div className="divide-y divide-slate-100 rounded-xl border border-slate-200">
                  {activeChecklist.items.map((item) => (
                    <div
                      key={item.id}
                      className="flex flex-wrap items-center justify-between gap-3 px-4 py-3"
                    >
                      <div className="flex items-center gap-3">
                        {itemStatusIcon(item.statut)}
                        <div>
                          <p className="text-sm font-medium text-slate-900">
                            {item.nomPiece}
                          </p>
                          {item.documentEntrepriseId != null && (
                            <p className="text-xs text-slate-500">
                              Document entreprise #{item.documentEntrepriseId}
                            </p>
                          )}
                        </div>
                      </div>

                      <div className="flex items-center gap-2">
                        <span
                          className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${itemBadgeClass(
                            item.statut
                          )}`}
                        >
                          {item.statut}
                        </span>
                        {item.statut !== "PRETE" && (
                          <button
                            type="button"
                            disabled={updatingItemId === item.id}
                            onClick={() =>
                              void handleMarkReady(activeChecklist.id, item.id)
                            }
                            className="rounded-lg bg-slate-900 px-3 py-1.5 text-xs font-semibold text-white transition hover:bg-slate-800 disabled:opacity-50"
                          >
                            {updatingItemId === item.id
                              ? "Mise à jour..."
                              : "Marquer prête"}
                          </button>
                        )}
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </section>
        </div>
      )}
    </div>
  );
}
