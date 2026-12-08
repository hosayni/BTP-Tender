import { useCallback, useEffect, useState, type FormEvent } from "react";
import {
  Building,
  Calendar,
  ChevronDown,
  ChevronUp,
  FileText,
  Filter,
  MapPin,
  Plus,
  RefreshCw,
  RotateCcw,
  ScanLine,
  Search,
  X,
} from "lucide-react";
import { createAppelOffre, fetchAppelsOffres } from "../services/appelOffreApi";
import type { AppelOffre, AppelOffreFilters } from "../types/appelOffre";

const SECTEURS = [
  "Bâtiment",
  "Infrastructure & Routes",
  "Hydraulique",
  "VRD",
  "Ouvrages d'art",
  "Travaux maritimes",
  "Énergie & Éclairage",
];

const LOCALISATIONS = [
  "Casablanca",
  "Rabat",
  "Tanger",
  "Marrakech",
  "Fès",
  "Agadir",
  "Oujda",
  "Meknès",
  "Kénitra",
];

export function AppelsOffresPage() {
  const [appelsOffres, setAppelsOffres] = useState<AppelOffre[]>([]);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);
  const [expandedIds, setExpandedIds] = useState<Record<number, boolean>>({});

  const [motCle, setMotCle] = useState("");
  const [secteur, setSecteur] = useState("");
  const [localisation, setLocalisation] = useState("");
  const [ouvertUniquement, setOuvertUniquement] = useState(false);

  const [isModalOpen, setIsModalOpen] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [newRef, setNewRef] = useState("");
  const [newObjet, setNewObjet] = useState("");
  const [newOrganisme, setNewOrganisme] = useState("");
  const [newSecteur, setNewSecteur] = useState(SECTEURS[0]);
  const [newLocalisation, setNewLocalisation] = useState(LOCALISATIONS[0]);
  const [newDateLimite, setNewDateLimite] = useState("");
  const [newNomFichier, setNewNomFichier] = useState("cps.pdf");
  const [newTypeDoc, setNewTypeDoc] = useState("CPS");
  const [newEstScanne, setNewEstScanne] = useState(false);

  const loadData = useCallback(async (activeFilters: AppelOffreFilters) => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchAppelsOffres(activeFilters);
      setAppelsOffres(data);
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Impossible de charger les appels d'offres."
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadData({
      secteur,
      localisation,
      motCle,
      ouvertUniquement,
    });
  }, [loadData, secteur, localisation, motCle, ouvertUniquement]);

  const handleResetFilters = () => {
    setMotCle("");
    setSecteur("");
    setLocalisation("");
    setOuvertUniquement(false);
  };

  const toggleDocuments = (id: number) => {
    setExpandedIds((prev) => ({ ...prev, [id]: !prev[id] }));
  };

  const handleImportSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    setSubmitError(null);
    try {
      await createAppelOffre({
        reference: newRef,
        objet: newObjet,
        organisme: newOrganisme,
        secteur: newSecteur,
        localisation: newLocalisation,
        dateLimite: newDateLimite.length === 16 ? `${newDateLimite}:00` : newDateLimite,
        documents: newNomFichier.trim()
          ? [
              {
                nomFichier: newNomFichier.trim(),
                type: newTypeDoc,
                estScanne: newEstScanne,
              },
            ]
          : [],
      });
      setIsModalOpen(false);
      setNewRef("");
      setNewObjet("");
      setNewOrganisme("");
      setNewDateLimite("");
      setNewNomFichier("cps.pdf");
      setNewEstScanne(false);
      await loadData({ secteur, localisation, motCle, ouvertUniquement });
    } catch (err) {
      setSubmitError(
        err instanceof Error ? err.message : "Erreur lors de l'import."
      );
    } finally {
      setSubmitting(false);
    }
  };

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
          <h1 className="text-2xl font-bold text-slate-900">Appels d'Offres BTP</h1>
          <p className="mt-1 text-sm text-slate-600">
            Consultez et filtrez les marchés publics BTP collectés au Maroc.
          </p>
        </div>

        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() =>
              void loadData({ secteur, localisation, motCle, ouvertUniquement })
            }
            className="inline-flex items-center gap-2 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-sm font-medium text-slate-700 transition hover:bg-slate-50"
          >
            <RefreshCw className="h-4 w-4" />
            <span>Actualiser</span>
          </button>
          <button
            type="button"
            onClick={() => setIsModalOpen(true)}
            className="inline-flex items-center gap-2 rounded-lg bg-amber-500 px-4 py-2 text-sm font-semibold text-slate-950 transition hover:bg-amber-400"
          >
            <Plus className="h-4 w-4" />
            <span>Importer un AO</span>
          </button>
        </div>
      </div>

      <section className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
        <div className="mb-3 flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-slate-500">
          <Filter className="h-3.5 w-3.5" />
          <span>Recherche & filtres multi-critères</span>
        </div>

        <div className="grid grid-cols-1 gap-3 md:grid-cols-4">
          <div className="relative md:col-span-2">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={motCle}
              onChange={(e) => setMotCle(e.target.value)}
              placeholder="Rechercher par référence, objet ou organisme..."
              className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
            />
          </div>

          <select
            value={secteur}
            onChange={(e) => setSecteur(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
          >
            <option value="">Tous les secteurs</option>
            {SECTEURS.map((s) => (
              <option key={s} value={s}>
                {s}
              </option>
            ))}
          </select>

          <select
            value={localisation}
            onChange={(e) => setLocalisation(e.target.value)}
            className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
          >
            <option value="">Toutes les villes</option>
            {LOCALISATIONS.map((loc) => (
              <option key={loc} value={loc}>
                {loc}
              </option>
            ))}
          </select>
        </div>

        <div className="mt-3 flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-3">
          <label className="inline-flex cursor-pointer items-center gap-2 text-sm text-slate-700">
            <input
              type="checkbox"
              checked={ouvertUniquement}
              onChange={(e) => setOuvertUniquement(e.target.checked)}
              className="h-4 w-4 rounded border-slate-300 text-amber-500 focus:ring-amber-500"
            />
            <span>Appels d'offres ouverts uniquement</span>
          </label>

          <button
            type="button"
            onClick={handleResetFilters}
            className="inline-flex items-center gap-1.5 text-xs font-medium text-slate-600 hover:text-slate-900"
          >
            <RotateCcw className="h-3.5 w-3.5" />
            <span>Réinitialiser les filtres</span>
          </button>
        </div>
      </section>

      {error && (
        <div className="flex items-center justify-between rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
          <span>{error}</span>
          <button
            type="button"
            onClick={() =>
              void loadData({ secteur, localisation, motCle, ouvertUniquement })
            }
            className="rounded-md bg-red-100 px-3 py-1 text-xs font-semibold text-red-800 hover:bg-red-200"
          >
            Réessayer
          </button>
        </div>
      )}

      {loading ? (
        <div className="rounded-2xl border border-slate-200 bg-white p-10 text-center text-sm text-slate-500">
          Chargement des appels d'offres...
        </div>
      ) : appelsOffres.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-10 text-center">
          <FileText className="mx-auto h-10 w-10 text-slate-400" />
          <h2 className="mt-3 text-base font-semibold text-slate-900">
            Aucun appel d'offres trouvé
          </h2>
          <p className="mt-1 text-sm text-slate-500">
            Modifiez vos critères de recherche ou importez un nouvel appel d'offres.
          </p>
        </div>
      ) : (
        <div className="space-y-4">
          {appelsOffres.map((ao) => {
            const isExpanded = Boolean(expandedIds[ao.id]);
            return (
              <article
                key={ao.id}
                className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:border-slate-300"
              >
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div className="space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="rounded-md bg-slate-100 px-2.5 py-0.5 font-mono text-xs font-semibold text-slate-800">
                        {ao.reference}
                      </span>
                      <span
                        className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                          ao.ouvert
                            ? "bg-emerald-100 text-emerald-800"
                            : "bg-slate-200 text-slate-700"
                        }`}
                      >
                        {ao.ouvert ? "Ouvert" : "Clôturé"}
                      </span>
                      <span className="rounded-full bg-amber-100 px-2.5 py-0.5 text-xs font-medium text-amber-800">
                        {ao.secteur}
                      </span>
                    </div>
                    <h2 className="text-base font-semibold text-slate-900">
                      {ao.objet}
                    </h2>
                  </div>

                  <div className="flex items-center gap-1.5 text-xs font-medium text-slate-600">
                    <Calendar className="h-4 w-4 text-slate-400" />
                    <span>Limite : {formatDate(ao.dateLimite)}</span>
                  </div>
                </div>

                <div className="mt-3 flex flex-wrap items-center gap-5 text-sm text-slate-600">
                  <span className="inline-flex items-center gap-1.5">
                    <Building className="h-4 w-4 text-slate-400" />
                    {ao.organisme}
                  </span>
                  <span className="inline-flex items-center gap-1.5">
                    <MapPin className="h-4 w-4 text-slate-400" />
                    {ao.localisation}
                  </span>
                </div>

                <div className="mt-4 border-t border-slate-100 pt-3">
                  <button
                    type="button"
                    onClick={() => toggleDocuments(ao.id)}
                    className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-700 hover:text-slate-900"
                  >
                    <FileText className="h-3.5 w-3.5" />
                    <span>
                      Documents associés ({ao.documents?.length ?? 0})
                    </span>
                    {isExpanded ? (
                      <ChevronUp className="h-3.5 w-3.5" />
                    ) : (
                      <ChevronDown className="h-3.5 w-3.5" />
                    )}
                  </button>

                  {isExpanded && (
                    <div className="mt-2 space-y-2">
                      {ao.documents && ao.documents.length > 0 ? (
                        ao.documents.map((doc) => (
                          <div
                            key={doc.id}
                            className="flex items-center justify-between rounded-lg bg-slate-50 px-3 py-2 text-xs"
                          >
                            <div className="flex items-center gap-2 font-medium text-slate-800">
                              <FileText className="h-3.5 w-3.5 text-slate-500" />
                              <span>{doc.nomFichier}</span>
                              <span className="rounded bg-slate-200 px-1.5 py-0.5 text-[11px] text-slate-700">
                                {doc.type}
                              </span>
                            </div>
                            {doc.estScanne && (
                              <span className="inline-flex items-center gap-1 rounded bg-amber-100 px-2 py-0.5 text-[11px] font-medium text-amber-800">
                                <ScanLine className="h-3 w-3" />
                                OCR requis
                              </span>
                            )}
                          </div>
                        ))
                      ) : (
                        <p className="text-xs text-slate-500">
                          Aucun document attaché à cet appel d'offres.
                        </p>
                      )}
                    </div>
                  )}
                </div>
              </article>
            );
          })}
        </div>
      )}

      {isModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/50 p-4">
          <div className="w-full max-w-lg rounded-2xl bg-white p-6 shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h2 className="text-lg font-bold text-slate-900">
                Importer un Appel d'Offres
              </h2>
              <button
                type="button"
                onClick={() => setIsModalOpen(false)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-700"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <form onSubmit={handleImportSubmit} className="mt-4 space-y-3">
              {submitError && (
                <div className="rounded-lg bg-red-50 px-3 py-2 text-xs text-red-700">
                  {submitError}
                </div>
              )}

              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">
                    Référence *
                  </label>
                  <input
                    required
                    value={newRef}
                    onChange={(e) => setNewRef(e.target.value)}
                    placeholder="AO-2026-045"
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">
                    Date limite *
                  </label>
                  <input
                    required
                    type="datetime-local"
                    value={newDateLimite}
                    onChange={(e) => setNewDateLimite(e.target.value)}
                    className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
              </div>

              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">
                  Objet *
                </label>
                <textarea
                  required
                  rows={2}
                  value={newObjet}
                  onChange={(e) => setNewObjet(e.target.value)}
                  placeholder="Construction d'un centre hospitalier régional..."
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>

              <div>
                <label className="mb-1 block text-xs font-medium text-slate-700">
                  Organisme *
                </label>
                <input
                  required
                  value={newOrganisme}
                  onChange={(e) => setNewOrganisme(e.target.value)}
                  placeholder="Ministère de la Santé / AREF / ONEE..."
                  className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                />
              </div>

              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">
                    Secteur *
                  </label>
                  <select
                    value={newSecteur}
                    onChange={(e) => setNewSecteur(e.target.value)}
                    className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                  >
                    {SECTEURS.map((s) => (
                      <option key={s} value={s}>
                        {s}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">
                    Localisation *
                  </label>
                  <select
                    value={newLocalisation}
                    onChange={(e) => setNewLocalisation(e.target.value)}
                    className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                  >
                    {LOCALISATIONS.map((loc) => (
                      <option key={loc} value={loc}>
                        {loc}
                      </option>
                    ))}
                  </select>
                </div>
              </div>

              <div className="rounded-xl border border-slate-200 bg-slate-50 p-3">
                <span className="block text-xs font-semibold text-slate-700">
                  Document initial (optionnel)
                </span>
                <div className="mt-2 grid grid-cols-1 gap-2 sm:grid-cols-2">
                  <input
                    value={newNomFichier}
                    onChange={(e) => setNewNomFichier(e.target.value)}
                    placeholder="cps.pdf"
                    className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
                  />
                  <select
                    value={newTypeDoc}
                    onChange={(e) => setNewTypeDoc(e.target.value)}
                    className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
                  >
                    <option value="CPS">CPS</option>
                    <option value="RC">RC</option>
                    <option value="AVIS">Avis</option>
                  </select>
                </div>
                <label className="mt-2 inline-flex items-center gap-2 text-xs text-slate-700">
                  <input
                    type="checkbox"
                    checked={newEstScanne}
                    onChange={(e) => setNewEstScanne(e.target.checked)}
                    className="h-3.5 w-3.5 rounded border-slate-300"
                  />
                  <span>Document scanné (nécessite OCR)</span>
                </label>
              </div>

              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setIsModalOpen(false)}
                  className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
                >
                  Annuler
                </button>
                <button
                  type="submit"
                  disabled={submitting}
                  className="rounded-lg bg-amber-500 px-4 py-2 text-sm font-semibold text-slate-950 hover:bg-amber-400 disabled:opacity-50"
                >
                  {submitting ? "Importation..." : "Enregistrer"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
