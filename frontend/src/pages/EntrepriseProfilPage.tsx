import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import {
  AlertCircle,
  Building2,
  CheckCircle2,
  FileCheck2,
  FileWarning,
  Plus,
  RefreshCw,
  Save,
  Trash2,
  UserPlus,
  Users,
} from "lucide-react";
import {
  addDocumentEntreprise,
  createEntreprise,
  createUtilisateurEntreprise,
  deleteDocumentEntreprise,
  fetchDocumentsEntreprise,
  fetchEntreprises,
  fetchUtilisateursEntreprise,
  renouvelerDocumentEntreprise,
  updateEntreprise,
  updateUtilisateurEntreprise,
} from "../services/entrepriseApi";
import type {
  DocumentEntreprise,
  Entreprise,
  RoleUtilisateur,
  StatutDocument,
  Utilisateur,
} from "../types/entreprise";

const ASSIGNABLE_ROLES: Exclude<RoleUtilisateur, "ADMIN_PLATEFORME">[] = [
  "ADMIN_ENTREPRISE",
  "RESP_MARCHES",
  "RESP_TECHNIQUE",
  "RESP_ADMIN_FINANCIER",
];

const STATUTS_DOCUMENT: StatutDocument[] = [
  "VALIDE",
  "EXPIRE",
  "A_RENOUVELER",
  "EN_ATTENTE",
];

export function EntrepriseProfilPage() {
  const [entreprises, setEntreprises] = useState<Entreprise[]>([]);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  // Formulaire profil entreprise
  const [raisonSociale, setRaisonSociale] = useState("");
  const [secteurActivite, setSecteurActivite] = useState("");
  const [localisation, setLocalisation] = useState("");
  const [qualificationsText, setQualificationsText] = useState("");
  const [capaciteFinanciere, setCapaciteFinanciere] = useState("");
  const [savingProfil, setSavingProfil] = useState(false);

  // Création nouvelle entreprise (réservée ADMIN_PLATEFORME côté backend)
  const [showCreateModal, setShowCreateModal] = useState(false);
  const [newRaisonSociale, setNewRaisonSociale] = useState("");
  const [newSecteur, setNewSecteur] = useState("");
  const [newLocalisation, setNewLocalisation] = useState("");
  const [newQualifications, setNewQualifications] = useState("");
  const [newCapacite, setNewCapacite] = useState("");

  // Documents
  const [documents, setDocuments] = useState<DocumentEntreprise[]>([]);
  const [validesUniquement, setValidesUniquement] = useState(false);
  const [loadingDocs, setLoadingDocs] = useState(false);
  const [docType, setDocType] = useState("");
  const [docUrl, setDocUrl] = useState("");
  const [docExpiration, setDocExpiration] = useState("");
  const [docStatut, setDocStatut] = useState<StatutDocument>("VALIDE");
  const [renewDocId, setRenewDocId] = useState<number | null>(null);
  const [renewUrl, setRenewUrl] = useState("");
  const [renewDate, setRenewDate] = useState("");

  // Utilisateurs
  const [utilisateurs, setUtilisateurs] = useState<Utilisateur[]>([]);
  const [loadingUsers, setLoadingUsers] = useState(false);
  const [usersError, setUsersError] = useState<string | null>(null);
  const [editingUserId, setEditingUserId] = useState<number | null>(null);
  const [userKeycloakId, setUserKeycloakId] = useState("");
  const [userNom, setUserNom] = useState("");
  const [userEmail, setUserEmail] = useState("");
  const [userRole, setUserRole] =
    useState<Exclude<RoleUtilisateur, "ADMIN_PLATEFORME">>("RESP_MARCHES");

  const selectedIdRef = useRef<number | null>(selectedId);
  selectedIdRef.current = selectedId;

  const selectedEntreprise = entreprises.find((e) => e.id === selectedId) ?? null;

  const populateForm = useCallback((ent: Entreprise) => {
    setRaisonSociale(ent.raisonSociale);
    setSecteurActivite(ent.secteurActivite);
    setLocalisation(ent.localisation);
    setQualificationsText(ent.qualifications.join(", "));
    setCapaciteFinanciere(ent.capaciteFinanciere != null ? String(ent.capaciteFinanciere) : "");
  }, []);

  const loadEntreprises = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchEntreprises();
      setEntreprises(data);
      if (data.length > 0) {
        const current = data.find((e) => e.id === selectedIdRef.current) ?? data[0];
        setSelectedId(current.id);
        populateForm(current);
      } else {
        setSelectedId(null);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erreur lors du chargement des entreprises.");
    } finally {
      setLoading(false);
    }
  }, [populateForm]);

  const loadDocuments = useCallback(async (entId: number, onlyValid: boolean) => {
    setLoadingDocs(true);
    try {
      const docs = await fetchDocumentsEntreprise(entId, onlyValid);
      setDocuments(docs);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erreur lors du chargement des documents.");
    } finally {
      setLoadingDocs(false);
    }
  }, []);

  const loadUtilisateurs = useCallback(async (entId: number) => {
    setLoadingUsers(true);
    setUsersError(null);
    try {
      const users = await fetchUtilisateursEntreprise(entId);
      setUtilisateurs(users);
    } catch (err) {
      setUtilisateurs([]);
      setUsersError(
        err instanceof Error ? err.message : "Impossible de charger les utilisateurs."
      );
    } finally {
      setLoadingUsers(false);
    }
  }, []);

  useEffect(() => {
    void loadEntreprises();
  }, [loadEntreprises]);

  useEffect(() => {
    if (selectedId != null) {
      void loadDocuments(selectedId, validesUniquement);
      void loadUtilisateurs(selectedId);
    }
  }, [selectedId, validesUniquement, loadDocuments, loadUtilisateurs]);

  const handleSelectEntreprise = (id: number) => {
    setSelectedId(id);
    const found = entreprises.find((e) => e.id === id);
    if (found) {
      populateForm(found);
    }
    setSuccessMsg(null);
    setError(null);
  };

  const parseQualifications = (raw: string): string[] =>
    raw
      .split(",")
      .map((q) => q.trim())
      .filter((q) => q.length > 0);

  const handleUpdateProfil = async (e: FormEvent) => {
    e.preventDefault();
    if (selectedId == null) return;
    setSavingProfil(true);
    setError(null);
    setSuccessMsg(null);
    try {
      const updated = await updateEntreprise(selectedId, {
        raisonSociale,
        secteurActivite,
        localisation,
        qualifications: parseQualifications(qualificationsText),
        capaciteFinanciere: capaciteFinanciere.trim() ? Number(capaciteFinanciere) : null,
      });
      setEntreprises((prev) => prev.map((item) => (item.id === updated.id ? updated : item)));
      populateForm(updated);
      setSuccessMsg("Profil entreprise mis à jour avec succès.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erreur lors de la mise à jour.");
    } finally {
      setSavingProfil(false);
    }
  };

  const handleCreateEntreprise = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setSuccessMsg(null);
    try {
      const created = await createEntreprise({
        raisonSociale: newRaisonSociale,
        secteurActivite: newSecteur,
        localisation: newLocalisation,
        qualifications: parseQualifications(newQualifications),
        capaciteFinanciere: newCapacite.trim() ? Number(newCapacite) : null,
      });
      setEntreprises((prev) => [...prev, created]);
      setSelectedId(created.id);
      populateForm(created);
      setShowCreateModal(false);
      setNewRaisonSociale("");
      setNewSecteur("");
      setNewLocalisation("");
      setNewQualifications("");
      setNewCapacite("");
      setSuccessMsg(`Entreprise "${created.raisonSociale}" créée.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erreur lors de la création.");
    }
  };

  const handleAddDocument = async (e: FormEvent) => {
    e.preventDefault();
    if (selectedId == null) return;
    setError(null);
    setSuccessMsg(null);
    try {
      await addDocumentEntreprise(selectedId, {
        typeDocument: docType,
        fichierUrl: docUrl,
        dateExpiration: docExpiration || null,
        statut: docStatut,
      });
      setDocType("");
      setDocUrl("");
      setDocExpiration("");
      setDocStatut("VALIDE");
      await loadDocuments(selectedId, validesUniquement);
      await loadEntreprises();
      setSuccessMsg("Document ajouté à l'entreprise.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erreur lors de l'ajout du document.");
    }
  };

  const handleRenewDocument = async (e: FormEvent) => {
    e.preventDefault();
    if (selectedId == null || renewDocId == null) return;
    setError(null);
    setSuccessMsg(null);
    try {
      await renouvelerDocumentEntreprise(selectedId, renewDocId, {
        nouvelleUrl: renewUrl,
        nouvelleDateExpiration: renewDate,
      });
      setRenewDocId(null);
      setRenewUrl("");
      setRenewDate("");
      await loadDocuments(selectedId, validesUniquement);
      await loadEntreprises();
      setSuccessMsg("Document renouvelé avec succès.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erreur lors du renouvellement.");
    }
  };

  const handleDeleteDocument = async (docId: number) => {
    if (selectedId == null) return;
    setError(null);
    setSuccessMsg(null);
    try {
      await deleteDocumentEntreprise(selectedId, docId);
      await loadDocuments(selectedId, validesUniquement);
      await loadEntreprises();
      setSuccessMsg("Document supprimé.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erreur lors de la suppression.");
    }
  };

  const handleSaveUser = async (e: FormEvent) => {
    e.preventDefault();
    if (selectedId == null) return;
    setError(null);
    setSuccessMsg(null);
    try {
      const payload = {
        keycloakId: userKeycloakId,
        nom: userNom,
        email: userEmail,
        role: userRole,
      };
      if (editingUserId != null) {
        await updateUtilisateurEntreprise(selectedId, editingUserId, payload);
        setSuccessMsg("Utilisateur mis à jour.");
      } else {
        await createUtilisateurEntreprise(selectedId, payload);
        setSuccessMsg("Utilisateur rattaché à l'entreprise.");
      }
      setEditingUserId(null);
      setUserKeycloakId("");
      setUserNom("");
      setUserEmail("");
      setUserRole("RESP_MARCHES");
      await loadUtilisateurs(selectedId);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Erreur lors de l'enregistrement utilisateur.");
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Profil Entreprise</h1>
          <p className="text-sm text-slate-600">
            Gestion du profil BTP, des qualifications, des documents administratifs et des membres.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => void loadEntreprises()}
            className="inline-flex items-center gap-2 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
          >
            <RefreshCw className="h-4 w-4" />
            Actualiser
          </button>
          <button
            type="button"
            onClick={() => setShowCreateModal((prev) => !prev)}
            className="inline-flex items-center gap-2 rounded-lg bg-amber-500 px-4 py-2 text-sm font-semibold text-slate-950 hover:bg-amber-400"
          >
            <Plus className="h-4 w-4" />
            Nouvelle entreprise
          </button>
        </div>
      </div>

      {error && (
        <div className="flex items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {successMsg && (
        <div className="flex items-start gap-3 rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-800">
          <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{successMsg}</span>
        </div>
      )}

      {showCreateModal && (
        <form
          onSubmit={(e) => void handleCreateEntreprise(e)}
          className="space-y-4 rounded-2xl border border-amber-200 bg-amber-50/50 p-6"
        >
          <h2 className="text-lg font-semibold text-slate-900">
            Créer une entreprise (ADMIN_PLATEFORME)
          </h2>
          <div className="grid gap-4 md:grid-cols-3">
            <input
              required
              placeholder="Raison sociale"
              value={newRaisonSociale}
              onChange={(e) => setNewRaisonSociale(e.target.value)}
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
            />
            <input
              required
              placeholder="Secteur d'activité"
              value={newSecteur}
              onChange={(e) => setNewSecteur(e.target.value)}
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
            />
            <input
              required
              placeholder="Localisation"
              value={newLocalisation}
              onChange={(e) => setNewLocalisation(e.target.value)}
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
            />
            <input
              placeholder="Qualifications (séparées par virgule)"
              value={newQualifications}
              onChange={(e) => setNewQualifications(e.target.value)}
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm md:col-span-2"
            />
            <input
              type="number"
              min="0"
              step="0.01"
              placeholder="Capacité financière (MAD)"
              value={newCapacite}
              onChange={(e) => setNewCapacite(e.target.value)}
              className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
            />
          </div>
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setShowCreateModal(false)}
              className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm text-slate-700"
            >
              Annuler
            </button>
            <button
              type="submit"
              className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800"
            >
              Créer l'entreprise
            </button>
          </div>
        </form>
      )}

      {loading ? (
        <div className="rounded-2xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          Chargement du profil entreprise...
        </div>
      ) : entreprises.length === 0 ? (
        <div className="rounded-2xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-600">
          Aucune entreprise accessible pour votre compte.
        </div>
      ) : (
        <>
          {entreprises.length > 1 && (
            <div className="flex items-center gap-3 rounded-xl border border-slate-200 bg-white p-4">
              <Building2 className="h-5 w-5 text-amber-600" />
              <label className="text-sm font-medium text-slate-700">Entreprise active :</label>
              <select
                value={selectedId ?? ""}
                onChange={(e) => handleSelectEntreprise(Number(e.target.value))}
                className="rounded-lg border border-slate-300 px-3 py-1.5 text-sm"
              >
                {entreprises.map((ent) => (
                  <option key={ent.id} value={ent.id}>
                    {ent.raisonSociale} ({ent.localisation})
                  </option>
                ))}
              </select>
            </div>
          )}

          {selectedEntreprise && (
            <div className="space-y-6">
              {/* Formulaire informations générales */}
              <form
                onSubmit={(e) => void handleUpdateProfil(e)}
                className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm"
              >
                <div className="flex items-center justify-between">
                  <h2 className="text-lg font-semibold text-slate-900">
                    Informations générales
                  </h2>
                  <span className="rounded-full bg-emerald-100 px-3 py-1 text-xs font-medium text-emerald-800">
                    {selectedEntreprise.nombreDocumentsValides} document(s) valide(s)
                  </span>
                </div>

                <div className="grid gap-4 md:grid-cols-2">
                  <div>
                    <label className="mb-1 block text-xs font-medium text-slate-600">
                      Raison sociale
                    </label>
                    <input
                      required
                      value={raisonSociale}
                      onChange={(e) => setRaisonSociale(e.target.value)}
                      className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                    />
                  </div>
                  <div>
                    <label className="mb-1 block text-xs font-medium text-slate-600">
                      Secteur d'activité
                    </label>
                    <input
                      required
                      value={secteurActivite}
                      onChange={(e) => setSecteurActivite(e.target.value)}
                      className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                    />
                  </div>
                  <div>
                    <label className="mb-1 block text-xs font-medium text-slate-600">
                      Localisation
                    </label>
                    <input
                      required
                      value={localisation}
                      onChange={(e) => setLocalisation(e.target.value)}
                      className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                    />
                  </div>
                  <div>
                    <label className="mb-1 block text-xs font-medium text-slate-600">
                      Capacité financière (MAD)
                    </label>
                    <input
                      type="number"
                      min="0"
                      step="0.01"
                      value={capaciteFinanciere}
                      onChange={(e) => setCapaciteFinanciere(e.target.value)}
                      className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                    />
                  </div>
                  <div className="md:col-span-2">
                    <label className="mb-1 block text-xs font-medium text-slate-600">
                      Qualifications BTP (séparées par des virgules)
                    </label>
                    <input
                      value={qualificationsText}
                      onChange={(e) => setQualificationsText(e.target.value)}
                      placeholder="Ex: Classe 1, VRD, Hydraulique"
                      className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm"
                    />
                  </div>
                </div>

                <div className="flex justify-end">
                  <button
                    type="submit"
                    disabled={savingProfil}
                    className="inline-flex items-center gap-2 rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-50"
                  >
                    <Save className="h-4 w-4" />
                    {savingProfil ? "Enregistrement..." : "Enregistrer les modifications"}
                  </button>
                </div>
              </form>

              {/* Section Documents */}
              <div className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <h2 className="text-lg font-semibold text-slate-900">
                    Documents administratifs & qualifications
                  </h2>
                  <label className="inline-flex items-center gap-2 text-sm text-slate-700">
                    <input
                      type="checkbox"
                      checked={validesUniquement}
                      onChange={(e) => setValidesUniquement(e.target.checked)}
                      className="rounded border-slate-300"
                    />
                    Valides et non expirés uniquement
                  </label>
                </div>

                <form
                  onSubmit={(e) => void handleAddDocument(e)}
                  className="grid gap-3 rounded-xl bg-slate-50 p-4 md:grid-cols-5"
                >
                  <input
                    required
                    placeholder="Type (ex: CNSS, RC)"
                    value={docType}
                    onChange={(e) => setDocType(e.target.value)}
                    className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                  />
                  <input
                    required
                    placeholder="URL / référence fichier"
                    value={docUrl}
                    onChange={(e) => setDocUrl(e.target.value)}
                    className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm md:col-span-2"
                  />
                  <input
                    type="date"
                    value={docExpiration}
                    onChange={(e) => setDocExpiration(e.target.value)}
                    className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                  />
                  <div className="flex gap-2">
                    <select
                      value={docStatut}
                      onChange={(e) => setDocStatut(e.target.value as StatutDocument)}
                      className="flex-1 rounded-lg border border-slate-300 bg-white px-2 py-2 text-sm"
                    >
                      {STATUTS_DOCUMENT.map((s) => (
                        <option key={s} value={s}>
                          {s}
                        </option>
                      ))}
                    </select>
                    <button
                      type="submit"
                      className="rounded-lg bg-amber-500 px-3 py-2 text-sm font-semibold text-slate-950 hover:bg-amber-400"
                    >
                      Ajouter
                    </button>
                  </div>
                </form>

                {renewDocId != null && (
                  <form
                    onSubmit={(e) => void handleRenewDocument(e)}
                    className="grid gap-3 rounded-xl border border-amber-200 bg-amber-50 p-4 md:grid-cols-4"
                  >
                    <input
                      required
                      placeholder="Nouvelle URL du document"
                      value={renewUrl}
                      onChange={(e) => setRenewUrl(e.target.value)}
                      className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm md:col-span-2"
                    />
                    <input
                      required
                      type="date"
                      value={renewDate}
                      onChange={(e) => setRenewDate(e.target.value)}
                      className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                    />
                    <div className="flex gap-2">
                      <button
                        type="submit"
                        className="flex-1 rounded-lg bg-slate-900 px-3 py-2 text-sm font-medium text-white"
                      >
                        Confirmer
                      </button>
                      <button
                        type="button"
                        onClick={() => setRenewDocId(null)}
                        className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                      >
                        Annuler
                      </button>
                    </div>
                  </form>
                )}

                {loadingDocs ? (
                  <p className="text-sm text-slate-500">Chargement des documents...</p>
                ) : documents.length === 0 ? (
                  <p className="text-sm text-slate-500">Aucun document enregistré.</p>
                ) : (
                  <div className="divide-y divide-slate-100">
                    {documents.map((doc) => (
                      <div
                        key={doc.id}
                        className="flex flex-wrap items-center justify-between gap-3 py-3"
                      >
                        <div className="space-y-0.5">
                          <div className="flex items-center gap-2">
                            {doc.expire || doc.statut !== "VALIDE" ? (
                              <FileWarning className="h-4 w-4 text-red-600" />
                            ) : (
                              <FileCheck2 className="h-4 w-4 text-emerald-600" />
                            )}
                            <span className="font-medium text-slate-900">{doc.typeDocument}</span>
                            <span className="rounded bg-slate-100 px-2 py-0.5 text-xs text-slate-700">
                              Statut : {doc.statut}
                            </span>
                            {doc.expire && (
                              <span className="rounded bg-red-100 px-2 py-0.5 text-xs font-medium text-red-700">
                                Expiré réellement
                              </span>
                            )}
                          </div>
                          <p className="text-xs text-slate-500">
                            Référence : {doc.fichierUrl} • Expiration :{" "}
                            {doc.dateExpiration ?? "Non définie"}
                          </p>
                        </div>
                        <div className="flex items-center gap-2">
                          <button
                            type="button"
                            onClick={() => {
                              setRenewDocId(doc.id);
                              setRenewUrl(doc.fichierUrl);
                              setRenewDate(doc.dateExpiration ?? "");
                            }}
                            className="rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50"
                          >
                            Renouveler
                          </button>
                          <button
                            type="button"
                            onClick={() => void handleDeleteDocument(doc.id)}
                            className="rounded-lg border border-red-200 p-1.5 text-red-600 hover:bg-red-50"
                            title="Supprimer"
                          >
                            <Trash2 className="h-4 w-4" />
                          </button>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              {/* Section Utilisateurs */}
              <div className="space-y-4 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <div className="flex items-center gap-2">
                  <Users className="h-5 w-5 text-slate-700" />
                  <h2 className="text-lg font-semibold text-slate-900">
                    Utilisateurs de l'entreprise
                  </h2>
                </div>

                {usersError ? (
                  <p className="text-sm text-slate-600">{usersError}</p>
                ) : (
                  <>
                    <form
                      onSubmit={(e) => void handleSaveUser(e)}
                      className="grid gap-3 rounded-xl bg-slate-50 p-4 md:grid-cols-5"
                    >
                      <input
                        required
                        placeholder="Keycloak sub"
                        value={userKeycloakId}
                        onChange={(e) => setUserKeycloakId(e.target.value)}
                        className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                      />
                      <input
                        required
                        placeholder="Nom complet"
                        value={userNom}
                        onChange={(e) => setUserNom(e.target.value)}
                        className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                      />
                      <input
                        required
                        type="email"
                        placeholder="Email"
                        value={userEmail}
                        onChange={(e) => setUserEmail(e.target.value)}
                        className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm"
                      />
                      <select
                        value={userRole}
                        onChange={(e) =>
                          setUserRole(
                            e.target.value as Exclude<RoleUtilisateur, "ADMIN_PLATEFORME">
                          )
                        }
                        className="rounded-lg border border-slate-300 bg-white px-2 py-2 text-sm"
                      >
                        {ASSIGNABLE_ROLES.map((r) => (
                          <option key={r} value={r}>
                            {r}
                          </option>
                        ))}
                      </select>
                      <div className="flex gap-2">
                        <button
                          type="submit"
                          className="inline-flex flex-1 items-center justify-center gap-1 rounded-lg bg-slate-900 px-3 py-2 text-sm font-medium text-white hover:bg-slate-800"
                        >
                          <UserPlus className="h-4 w-4" />
                          {editingUserId != null ? "Mettre à jour" : "Ajouter"}
                        </button>
                        {editingUserId != null && (
                          <button
                            type="button"
                            onClick={() => {
                              setEditingUserId(null);
                              setUserKeycloakId("");
                              setUserNom("");
                              setUserEmail("");
                            }}
                            className="rounded-lg border border-slate-300 bg-white px-2 py-2 text-xs"
                          >
                            Annuler
                          </button>
                        )}
                      </div>
                    </form>

                    {loadingUsers ? (
                      <p className="text-sm text-slate-500">Chargement des utilisateurs...</p>
                    ) : utilisateurs.length === 0 ? (
                      <p className="text-sm text-slate-500">Aucun utilisateur rattaché.</p>
                    ) : (
                      <div className="divide-y divide-slate-100">
                        {utilisateurs.map((u) => (
                          <div
                            key={u.id}
                            className="flex flex-wrap items-center justify-between gap-3 py-2.5 text-sm"
                          >
                            <div>
                              <span className="font-medium text-slate-900">{u.nom}</span>{" "}
                              <span className="text-slate-500">({u.email})</span>
                              <span className="ml-2 rounded bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-700">
                                {u.role}
                              </span>
                            </div>
                            <button
                              type="button"
                              onClick={() => {
                                setEditingUserId(u.id);
                                setUserKeycloakId(u.keycloakId);
                                setUserNom(u.nom);
                                setUserEmail(u.email);
                                if (u.role !== "ADMIN_PLATEFORME") {
                                  setUserRole(u.role);
                                }
                              }}
                              className="rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50"
                            >
                              Modifier
                            </button>
                          </div>
                        ))}
                      </div>
                    )}
                  </>
                )}
              </div>
            </div>
          )}
        </>
      )}
    </div>
  );
}
