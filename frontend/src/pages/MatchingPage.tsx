import { useCallback, useEffect, useState, type FormEvent } from "react";
import {
  AlertCircle,
  AlertTriangle,
  CheckCircle2,
  GitCompareArrows,
  HelpCircle,
  History,
  Play,
  SlidersHorizontal,
  XCircle,
} from "lucide-react";
import { fetchAppelsOffres } from "../services/appelOffreApi";
import { fetchEntreprises } from "../services/entrepriseApi";
import {
  analyserMatching,
  fetchMatchingDetail,
  fetchMatchingHistory,
} from "../services/matchingApi";
import type { AppelOffre } from "../types/appelOffre";
import type { Entreprise } from "../types/entreprise";
import type {
  ExigencesAOPayload,
  ResultatMatching,
  StatutCritere,
} from "../types/matching";

function statutBadgeClass(statut: StatutCritere): string {
  switch (statut) {
    case "SATISFAIT":
      return "bg-emerald-100 text-emerald-800";
    case "NON_SATISFAIT":
      return "bg-red-100 text-red-800";
    case "INDISPONIBLE":
      return "bg-slate-100 text-slate-700";
  }
}

function sourceLabel(source: ResultatMatching["sourceExigences"]): string {
  switch (source) {
    case "AUCUNE":
      return "Données AO uniquement (sans exigences complémentaires)";
    case "SAISIE_MANUELLE":
      return "Exigences saisies manuellement (non extraites par l'IA)";
    case "EXTRACTION_IA":
      return "Exigences extraites par l'IA";
  }
}

export function MatchingPage() {
  const [entreprises, setEntreprises] = useState<Entreprise[]>([]);
  const [appelsOffres, setAppelsOffres] = useState<AppelOffre[]>([]);
  const [selectedEntrepriseId, setSelectedEntrepriseId] = useState<number | null>(null);
  const [selectedAoId, setSelectedAoId] = useState<number | null>(null);

  const [showManualExigences, setShowManualExigences] = useState(false);
  const [qualifsInput, setQualifsInput] = useState("");
  const [capaciteMinInput, setCapaciteMinInput] = useState("");
  const [cautionInput, setCautionInput] = useState("");
  const [piecesInput, setPiecesInput] = useState("");

  const [currentResult, setCurrentResult] = useState<ResultatMatching | null>(null);
  const [history, setHistory] = useState<ResultatMatching[]>([]);

  const [loadingInit, setLoadingInit] = useState(true);
  const [running, setRunning] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const loadHistory = useCallback(async (entrepriseId: number) => {
    try {
      const list = await fetchMatchingHistory(entrepriseId);
      setHistory(list);
    } catch (err) {
      setError(
        err instanceof Error ? err.message : "Impossible de charger l'historique des matchings."
      );
    }
  }, []);

  useEffect(() => {
    let active = true;
    async function init() {
      setLoadingInit(true);
      setError(null);
      try {
        const [ents, aos] = await Promise.all([fetchEntreprises(), fetchAppelsOffres()]);
        if (!active) return;
        setEntreprises(ents);
        setAppelsOffres(aos);
        if (ents.length > 0) {
          setSelectedEntrepriseId(ents[0].id);
          await loadHistory(ents[0].id);
        }
        if (aos.length > 0) {
          setSelectedAoId(aos[0].id);
        }
      } catch (err) {
        if (!active) return;
        setError(err instanceof Error ? err.message : "Erreur lors du chargement initial.");
      } finally {
        if (active) setLoadingInit(false);
      }
    }
    void init();
    return () => {
      active = false;
    };
  }, [loadHistory]);

  const handleEntrepriseChange = async (id: number) => {
    setSelectedEntrepriseId(id);
    setCurrentResult(null);
    setError(null);
    await loadHistory(id);
  };

  const splitCsv = (raw: string): string[] =>
    raw
      .split(",")
      .map((item) => item.trim())
      .filter((item) => item.length > 0);

  const handleRunMatching = async (e: FormEvent) => {
    e.preventDefault();
    if (selectedEntrepriseId == null || selectedAoId == null) return;

    setRunning(true);
    setError(null);
    try {
      let payload: ExigencesAOPayload | undefined;
      if (showManualExigences) {
        const qualificationsRequises = splitCsv(qualifsInput);
        const piecesExigees = splitCsv(piecesInput);
        const capaciteFinanciereMin = capaciteMinInput.trim()
          ? Number(capaciteMinInput)
          : null;
        const cautionProvisoire = cautionInput.trim() ? Number(cautionInput) : null;

        if (
          qualificationsRequises.length > 0 ||
          piecesExigees.length > 0 ||
          capaciteFinanciereMin != null ||
          cautionProvisoire != null
        ) {
          payload = {
            qualificationsRequises,
            capaciteFinanciereMin,
            cautionProvisoire,
            piecesExigees,
          };
        }
      }

      const result = await analyserMatching(selectedEntrepriseId, selectedAoId, payload);
      setCurrentResult(result);
      await loadHistory(selectedEntrepriseId);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erreur lors du calcul de matching.");
    } finally {
      setRunning(false);
    }
  };

  const handleSelectHistoryItem = async (matchingId: number) => {
    if (selectedEntrepriseId == null) return;
    setError(null);
    try {
      const detail = await fetchMatchingDetail(selectedEntrepriseId, matchingId);
      setCurrentResult(detail);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Impossible de charger ce résultat.");
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-slate-900">Matching Entreprise / Appel d'Offres</h1>
        <p className="text-sm text-slate-600">
          Évaluation pondérée (secteur, localisation, qualifications, capacité financière et
          documents) avec distinction entre critères manquants et données indisponibles.
        </p>
      </div>

      {error && (
        <div className="flex items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {loadingInit ? (
        <div className="rounded-2xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          Chargement des entreprises et des appels d'offres...
        </div>
      ) : (
        <form
          onSubmit={(e) => void handleRunMatching(e)}
          className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm"
        >
          <div className="grid gap-4 md:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-medium text-slate-600">Entreprise</label>
              <select
                required
                value={selectedEntrepriseId ?? ""}
                onChange={(e) => void handleEntrepriseChange(Number(e.target.value))}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              >
                {entreprises.length === 0 ? (
                  <option value="">Aucune entreprise accessible</option>
                ) : (
                  entreprises.map((ent) => (
                    <option key={ent.id} value={ent.id}>
                      {ent.raisonSociale} — {ent.secteurActivite} ({ent.localisation})
                    </option>
                  ))
                )}
              </select>
            </div>

            <div>
              <label className="mb-1 block text-xs font-medium text-slate-600">
                Appel d'Offres
              </label>
              <select
                required
                value={selectedAoId ?? ""}
                onChange={(e) => setSelectedAoId(Number(e.target.value))}
                className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
              >
                {appelsOffres.length === 0 ? (
                  <option value="">Aucun appel d'offres disponible</option>
                ) : (
                  appelsOffres.map((ao) => (
                    <option key={ao.id} value={ao.id}>
                      [{ao.reference}] {ao.objet} ({ao.localisation})
                    </option>
                  ))
                )}
              </select>
            </div>
          </div>

          <div className="border-t border-slate-100 pt-3">
            <button
              type="button"
              onClick={() => setShowManualExigences((prev) => !prev)}
              className="inline-flex items-center gap-2 text-xs font-semibold text-slate-700 hover:text-slate-900"
            >
              <SlidersHorizontal className="h-4 w-4 text-amber-600" />
              {showManualExigences
                ? "Masquer les exigences saisies manuellement"
                : "Ajouter des exigences manuelles (optionnel — en attente de l'extraction IA)"}
            </button>

            {showManualExigences && (
              <div className="mt-3 space-y-3 rounded-xl border border-amber-200 bg-amber-50/50 p-4">
                <p className="text-xs font-medium text-amber-900">
                  Saisie manuelle : ces exigences ne proviennent pas d'une extraction IA.
                </p>
                <div className="grid gap-3 md:grid-cols-2">
                  <input
                    placeholder="Qualifications requises (ex: Classe 1, VRD)"
                    value={qualifsInput}
                    onChange={(e) => setQualifsInput(e.target.value)}
                    className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                  />
                  <input
                    placeholder="Pièces exigées (ex: CNSS, Attestation Fiscale)"
                    value={piecesInput}
                    onChange={(e) => setPiecesInput(e.target.value)}
                    className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                  />
                  <input
                    type="number"
                    min="0"
                    step="0.01"
                    placeholder="Capacité financière minimale (MAD)"
                    value={capaciteMinInput}
                    onChange={(e) => setCapaciteMinInput(e.target.value)}
                    className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                  />
                  <input
                    type="number"
                    min="0"
                    step="0.01"
                    placeholder="Caution provisoire (MAD)"
                    value={cautionInput}
                    onChange={(e) => setCautionInput(e.target.value)}
                    className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                  />
                </div>
              </div>
            )}
          </div>

          <div className="flex justify-end">
            <button
              type="submit"
              disabled={running || selectedEntrepriseId == null || selectedAoId == null}
              className="inline-flex items-center gap-2 rounded-lg bg-amber-500 px-5 py-2.5 text-sm font-semibold text-slate-950 hover:bg-amber-400 disabled:opacity-50"
            >
              <Play className="h-4 w-4" />
              {running ? "Analyse en cours..." : "Lancer l'analyse"}
            </button>
          </div>
        </form>
      )}

      {currentResult && (
        <div className="space-y-5 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-4 border-b border-slate-100 pb-4">
            <div className="space-y-1">
              <div className="flex items-center gap-2">
                <GitCompareArrows className="h-5 w-5 text-amber-600" />
                <h2 className="text-lg font-bold text-slate-900">
                  Résultat — {currentResult.appelOffreReference}
                </h2>
              </div>
              <p className="text-xs text-slate-500">
                Source : {sourceLabel(currentResult.sourceExigences)} • Analysé le{" "}
                {new Date(currentResult.dateAnalyse).toLocaleString("fr-FR")}
              </p>
            </div>

            <div className="flex flex-wrap items-center gap-3">
              <div className="rounded-xl bg-slate-900 px-4 py-2 text-center text-white">
                <span className="block text-xs text-slate-300">Score global</span>
                <span className="text-2xl font-bold">{currentResult.scoreCompatibilite} / 100</span>
              </div>
              <div className="rounded-xl border border-slate-200 bg-slate-50 px-4 py-2 text-center">
                <span className="block text-xs text-slate-500">Couverture critères</span>
                <span className="text-lg font-semibold text-slate-900">
                  {currentResult.tauxCouverture}%
                </span>
              </div>
              {currentResult.scoreProvisoire && (
                <span className="rounded-full bg-amber-100 px-3 py-1 text-xs font-semibold text-amber-900">
                  Score provisoire (données incomplètes)
                </span>
              )}
            </div>
          </div>

          {currentResult.avertissements.length > 0 && (
            <div className="space-y-1 rounded-xl border border-amber-300 bg-amber-50 p-4 text-sm text-amber-900">
              <div className="flex items-center gap-2 font-semibold">
                <AlertTriangle className="h-4 w-4" />
                Avertissements
              </div>
              {currentResult.avertissements.map((w, idx) => (
                <p key={idx}>{w}</p>
              ))}
            </div>
          )}

          <div>
            <h3 className="mb-3 text-sm font-semibold text-slate-900">
              Détail d'évaluation des critères
            </h3>
            {currentResult.detailsEvaluation.length === 0 ? (
              <p className="text-sm text-slate-500">Aucun détail disponible.</p>
            ) : (
              <div className="grid gap-3 md:grid-cols-2">
                {currentResult.detailsEvaluation.map((crit, idx) => (
                  <div
                    key={`${crit.nomCritere}-${idx}`}
                    className="rounded-xl border border-slate-200 p-4"
                  >
                    <div className="mb-1.5 flex items-center justify-between gap-2">
                      <span className="font-semibold text-slate-900">{crit.nomCritere}</span>
                      <span
                        className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${statutBadgeClass(
                          crit.statut
                        )}`}
                      >
                        {crit.statut}
                      </span>
                    </div>
                    <p className="text-xs font-medium text-slate-600">
                      Points : {crit.pointsObtenus} / {crit.poidsMax}
                    </p>
                    <p className="mt-1 text-xs text-slate-700">{crit.detail}</p>
                  </div>
                ))}
              </div>
            )}
          </div>

          <div className="grid gap-4 md:grid-cols-3">
            <div className="rounded-xl border border-emerald-200 bg-emerald-50/50 p-4">
              <h4 className="mb-2 flex items-center gap-1.5 text-xs font-bold uppercase text-emerald-800">
                <CheckCircle2 className="h-4 w-4" />
                Critères satisfaits ({currentResult.criteresSatisfaits.length})
              </h4>
              <ul className="space-y-1 text-xs text-emerald-900">
                {currentResult.criteresSatisfaits.length === 0 ? (
                  <li>Aucun</li>
                ) : (
                  currentResult.criteresSatisfaits.map((c, i) => <li key={i}>• {c}</li>)
                )}
              </ul>
            </div>

            <div className="rounded-xl border border-red-200 bg-red-50/50 p-4">
              <h4 className="mb-2 flex items-center gap-1.5 text-xs font-bold uppercase text-red-800">
                <XCircle className="h-4 w-4" />
                Critères non satisfaits ({currentResult.criteresManquants.length})
              </h4>
              <ul className="space-y-1 text-xs text-red-900">
                {currentResult.criteresManquants.length === 0 ? (
                  <li>Aucun</li>
                ) : (
                  currentResult.criteresManquants.map((c, i) => <li key={i}>• {c}</li>)
                )}
              </ul>
            </div>

            <div className="rounded-xl border border-slate-200 bg-slate-50 p-4">
              <h4 className="mb-2 flex items-center gap-1.5 text-xs font-bold uppercase text-slate-700">
                <HelpCircle className="h-4 w-4" />
                Critères indisponibles ({currentResult.criteresIndisponibles.length})
              </h4>
              <ul className="space-y-1 text-xs text-slate-700">
                {currentResult.criteresIndisponibles.length === 0 ? (
                  <li>Aucun</li>
                ) : (
                  currentResult.criteresIndisponibles.map((c, i) => <li key={i}>• {c}</li>)
                )}
              </ul>
            </div>
          </div>
        </div>
      )}

      <div className="space-y-3 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex items-center gap-2">
          <History className="h-5 w-5 text-slate-700" />
          <h2 className="text-lg font-semibold text-slate-900">Historique des analyses</h2>
        </div>
        {history.length === 0 ? (
          <p className="text-sm text-slate-500">Aucune analyse enregistrée pour cette entreprise.</p>
        ) : (
          <div className="divide-y divide-slate-100">
            {history.map((item) => (
              <button
                key={item.id}
                type="button"
                onClick={() => void handleSelectHistoryItem(item.id)}
                className="flex w-full flex-wrap items-center justify-between gap-3 py-3 text-left hover:bg-slate-50"
              >
                <div>
                  <span className="font-semibold text-slate-900">
                    {item.appelOffreReference}
                  </span>
                  <span className="ml-2 text-xs text-slate-500">
                    {new Date(item.dateAnalyse).toLocaleString("fr-FR")}
                  </span>
                </div>
                <div className="flex items-center gap-2">
                  {item.scoreProvisoire && (
                    <span className="rounded-full bg-amber-100 px-2.5 py-0.5 text-xs font-medium text-amber-800">
                      Provisoire ({item.tauxCouverture}%)
                    </span>
                  )}
                  <span className="rounded-lg bg-slate-900 px-3 py-1 text-xs font-bold text-white">
                    {item.scoreCompatibilite} / 100
                  </span>
                </div>
              </button>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
