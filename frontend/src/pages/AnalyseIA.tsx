import { useRef, useState, type ChangeEvent, type DragEvent, type FormEvent } from "react";
import {
  AlertCircle,
  AlertTriangle,
  Award,
  BrainCircuit,
  Calendar,
  Check,
  CheckCircle2,
  ClipboardList,
  Clock,
  Code2,
  Coins,
  Copy,
  Database,
  FileSearch,
  FileText,
  Loader2,
  Plus,
  RotateCcw,
  ScanLine,
  Search,
  Trash2,
  Upload,
  Wrench,
} from "lucide-react";

interface CapaciteFinanciere {
  chiffre_affaires_min: number | null;
  caution_provisoire: number | null;
  estimation_cout: number | null;
  devise: string;
  exigences_financieres: string[];
}

interface EmbeddingStatus {
  dimension: number;
  stored: boolean;
  chunks_count: number;
  warning?: string | null;
}

interface MatchingPayload {
  qualificationsRequises: string[];
  capaciteFinanciereMin: number | null;
  cautionProvisoire: number | null;
  piecesExigees: string[];
}

interface AnalyzePdfResponse {
  status: string;
  appel_offre_id: number | null;
  reference: string | null;
  document_id: number | null;
  nom_fichier: string | null;
  type_document: string | null;
  est_scanne: boolean;
  ocr_applique: boolean;
  methode_extraction: string;
  langues_ocr: string | null;
  nombre_pages: number;
  texte_extrait: string;
  exigences_techniques: string[];
  qualifications_requises: string[];
  capacite_financiere: CapaciteFinanciere;
  capacite_financiere_min: number | null;
  caution_provisoire: number | null;
  estimation_cout: number | null;
  pieces_administratives: string[];
  clauses_eliminatoires: string[];
  delai_execution: string | null;
  date_limite_depot: string | null;
  date_limite_brute: string | null;
  matching_payload?: MatchingPayload;
  embedding: EmbeddingStatus;
  analyzed_at: string;
  rabbitmq_published?: boolean;
  rabbitmq_warning?: string;
}

interface SemanticSearchMatch {
  document_id: number;
  appel_offre_id: number | null;
  chunk_index: number;
  nom_fichier: string | null;
  document_type: string | null;
  contenu: string;
  similarity: number;
}

interface SemanticSearchResponse {
  query: string;
  count: number;
  results: SemanticSearchMatch[];
}

const ANALYZE_PDF_URL =
  import.meta.env.VITE_AI_ANALYZE_URL ?? "/api/ai/analyze-pdf";
const SEARCH_SIMILAR_URL =
  import.meta.env.VITE_AI_SEARCH_URL ?? "/api/ai/search-similar";

function formatMad(value: number | null | undefined): string {
  if (value === null || value === undefined || Number.isNaN(value)) {
    return "Non spécifié";
  }
  return `${value.toLocaleString("fr-MA", {
    minimumFractionDigits: 0,
    maximumFractionDigits: 2,
  })} MAD`;
}

function formatDeadline(iso: string | null): string {
  if (!iso) {
    return "Non détectée";
  }
  const parsed = new Date(iso);
  if (Number.isNaN(parsed.getTime())) {
    return iso;
  }
  const hasTime = iso.includes("T");
  return parsed.toLocaleString("fr-MA", {
    dateStyle: "long",
    ...(hasTime ? { timeStyle: "short" } : {}),
  });
}

type EditableListField =
  | "qualifications_requises"
  | "exigences_techniques"
  | "pieces_administratives";

export function AnalyseIA() {
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [isDragging, setIsDragging] = useState(false);
  const [documentType, setDocumentType] = useState<string>("");
  const [estScanne, setEstScanne] = useState<boolean>(false);
  const [documentId, setDocumentId] = useState<string>("");
  const [appelOffreId, setAppelOffreId] = useState<string>("");
  const [reference, setReference] = useState<string>("");
  const [publishEvent, setPublishEvent] = useState<boolean>(false);
  const [showAdvanced, setShowAdvanced] = useState<boolean>(false);

  const [loading, setLoading] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<AnalyzePdfResponse | null>(null);
  const [activeTab, setActiveTab] = useState<"text" | "json" | "matching">("text");
  const [copiedKey, setCopiedKey] = useState<string | null>(null);

  const [newQualif, setNewQualif] = useState("");
  const [newTech, setNewTech] = useState("");
  const [newPiece, setNewPiece] = useState("");

  const [searchQuery, setSearchQuery] = useState("");
  const [searching, setSearching] = useState(false);
  const [searchError, setSearchError] = useState<string | null>(null);
  const [searchResults, setSearchResults] = useState<SemanticSearchMatch[] | null>(
    null
  );

  const handleFileSelection = (file: File | null) => {
    setError(null);
    if (!file) {
      setSelectedFile(null);
      return;
    }
    if (
      file.type &&
      file.type !== "application/pdf" &&
      !file.name.toLowerCase().endsWith(".pdf")
    ) {
      setError("Veuillez sélectionner un fichier au format PDF (.pdf).");
      return;
    }
    setSelectedFile(file);
  };

  const onFileInputChange = (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0] ?? null;
    handleFileSelection(file);
  };

  const onDragOver = (event: DragEvent<HTMLDivElement>) => {
    event.preventDefault();
    setIsDragging(true);
  };

  const onDragLeave = (event: DragEvent<HTMLDivElement>) => {
    event.preventDefault();
    setIsDragging(false);
  };

  const onDrop = (event: DragEvent<HTMLDivElement>) => {
    event.preventDefault();
    setIsDragging(false);
    const file = event.dataTransfer.files?.[0] ?? null;
    handleFileSelection(file);
  };

  const handleReset = () => {
    setSelectedFile(null);
    setResult(null);
    setError(null);
    setDocumentType("");
    setEstScanne(false);
    setDocumentId("");
    setAppelOffreId("");
    setReference("");
    setPublishEvent(false);
    setNewQualif("");
    setNewTech("");
    setNewPiece("");
    if (fileInputRef.current) {
      fileInputRef.current.value = "";
    }
  };

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    if (!selectedFile) {
      setError("Veuillez d'abord sélectionner un document PDF (Avis, RC ou CPS).");
      return;
    }

    setLoading(true);
    setError(null);

    try {
      const formData = new FormData();
      formData.append("file", selectedFile);
      formData.append("est_scanne", String(estScanne));
      formData.append("save_embedding", "true");
      formData.append("publish_event", String(publishEvent));

      if (documentType) {
        formData.append("document_type", documentType);
      }
      if (documentId.trim()) {
        formData.append("document_id", documentId.trim());
      }
      if (appelOffreId.trim()) {
        formData.append("appel_offre_id", appelOffreId.trim());
      }
      if (reference.trim()) {
        formData.append("reference", reference.trim());
      }

      const response = await fetch(ANALYZE_PDF_URL, {
        method: "POST",
        body: formData,
      });

      if (!response.ok) {
        let message = `Erreur serveur (${response.status}) lors de l'analyse du PDF.`;
        try {
          const errBody = (await response.json()) as { detail?: string };
          if (errBody?.detail) {
            message = errBody.detail;
          }
        } catch {
          const rawText = await response.text();
          if (rawText) {
            message = rawText;
          }
        }
        throw new Error(message);
      }

      const data = (await response.json()) as AnalyzePdfResponse;
      setResult(data);
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Impossible de contacter le service d'analyse IA."
      );
    } finally {
      setLoading(false);
    }
  };

  const removeListItem = (field: EditableListField, index: number) => {
    if (!result) return;
    const updated = result[field].filter((_, i) => i !== index);
    setResult({ ...result, [field]: updated });
  };

  const addListItem = (
    field: EditableListField,
    value: string,
    clearInput: () => void
  ) => {
    const trimmed = value.trim();
    if (!result || !trimmed) return;
    if (!result[field].includes(trimmed)) {
      setResult({ ...result, [field]: [...result[field], trimmed] });
    }
    clearInput();
  };

  const buildMatchingPayload = (res: AnalyzePdfResponse): MatchingPayload => ({
    qualificationsRequises: res.qualifications_requises,
    capaciteFinanciereMin: res.capacite_financiere_min,
    cautionProvisoire: res.caution_provisoire,
    piecesExigees: res.pieces_administratives,
  });

  const handleCopy = async (key: string, payload: unknown) => {
    try {
      await navigator.clipboard.writeText(JSON.stringify(payload, null, 2));
      setCopiedKey(key);
      setTimeout(() => setCopiedKey(null), 2000);
    } catch {
      setCopiedKey(null);
    }
  };

  const handleSemanticSearch = async (event: FormEvent) => {
    event.preventDefault();
    if (!searchQuery.trim()) return;
    setSearching(true);
    setSearchError(null);
    try {
      const response = await fetch(SEARCH_SIMILAR_URL, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ query: searchQuery.trim(), top_k: 5 }),
      });
      if (!response.ok) {
        let detail = `Erreur (${response.status}) lors de la recherche vectorielle.`;
        try {
          const errBody = (await response.json()) as { detail?: string };
          if (errBody?.detail) detail = errBody.detail;
        } catch {
          // ignore
        }
        throw new Error(detail);
      }
      const data = (await response.json()) as SemanticSearchResponse;
      setSearchResults(data.results);
    } catch (err) {
      setSearchError(
        err instanceof Error
          ? err.message
          : "Recherche sémantique pgvector indisponible."
      );
      setSearchResults(null);
    } finally {
      setSearching(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <h1 className="flex items-center gap-2.5 text-2xl font-bold text-slate-900">
            <BrainCircuit className="h-7 w-7 text-amber-500" />
            <span>Analyse IA &amp; OCR des Documents AO</span>
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Importez un PDF (Avis, RC, CPS) pour extraire le texte (avec OCR
            automatique FR/AR si scanné), structurer les exigences, vérifier les
            clauses éliminatoires et générer les vecteurs pgvector.
          </p>
        </div>

        {(selectedFile || result) && (
          <button
            type="button"
            onClick={handleReset}
            className="inline-flex items-center gap-2 rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-sm font-medium text-slate-700 transition hover:bg-slate-50"
          >
            <RotateCcw className="h-4 w-4" />
            <span>Nouvelle analyse</span>
          </button>
        )}
      </div>

      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <form onSubmit={handleSubmit} className="space-y-5">
          <div
            onDragOver={onDragOver}
            onDragLeave={onDragLeave}
            onDrop={onDrop}
            onClick={() => fileInputRef.current?.click()}
            className={`cursor-pointer rounded-xl border-2 border-dashed p-8 text-center transition ${
              isDragging
                ? "border-amber-500 bg-amber-50/60"
                : selectedFile
                  ? "border-emerald-400 bg-emerald-50/40"
                  : "border-slate-300 bg-slate-50 hover:border-amber-400 hover:bg-amber-50/30"
            }`}
          >
            <input
              ref={fileInputRef}
              type="file"
              accept=".pdf,application/pdf"
              onChange={onFileInputChange}
              className="hidden"
            />
            <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-xl bg-amber-100 text-amber-700">
              {selectedFile ? (
                <FileText className="h-6 w-6 text-emerald-700" />
              ) : (
                <Upload className="h-6 w-6" />
              )}
            </div>
            {selectedFile ? (
              <div className="mt-3 space-y-1">
                <p className="text-sm font-semibold text-slate-900">
                  {selectedFile.name}
                </p>
                <p className="text-xs text-slate-500">
                  {(selectedFile.size / 1024).toFixed(1)} Ko • Cliquez ou glissez un
                  autre PDF pour remplacer
                </p>
              </div>
            ) : (
              <div className="mt-3 space-y-1">
                <p className="text-sm font-semibold text-slate-800">
                  Glissez-déposez un document PDF ici, ou cliquez pour parcourir
                </p>
                <p className="text-xs text-slate-500">
                  Formats supportés : Avis d&apos;appel d&apos;offres, Règlement de
                  Consultation (RC), CPS (natif ou scanné FR/AR)
                </p>
              </div>
            )}
          </div>

          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            <div>
              <label className="mb-1.5 block text-xs font-semibold uppercase tracking-wide text-slate-600">
                Type de document
              </label>
              <select
                value={documentType}
                onChange={(e) => setDocumentType(e.target.value)}
                className="w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
              >
                <option value="">Détection automatique</option>
                <option value="CPS">CPS (Cahier des Prescriptions Spéciales)</option>
                <option value="RC">RC (Règlement de Consultation)</option>
                <option value="AVIS">Avis d&apos;appel d&apos;offres</option>
              </select>
            </div>

            <div className="flex flex-col justify-end">
              <label className="inline-flex cursor-pointer items-center gap-2.5 rounded-lg border border-slate-200 bg-slate-50 px-3.5 py-2.5 text-sm text-slate-700">
                <input
                  type="checkbox"
                  checked={estScanne}
                  onChange={(e) => setEstScanne(e.target.checked)}
                  className="h-4 w-4 rounded border-slate-300 text-amber-500 focus:ring-amber-500"
                />
                <ScanLine className="h-4 w-4 text-amber-600" />
                <span>
                  Forcer l&apos;OCR (PDF scanné — Français / Arabe)
                </span>
              </label>
            </div>
          </div>

          <div>
            <button
              type="button"
              onClick={() => setShowAdvanced((prev) => !prev)}
              className="text-xs font-semibold text-slate-600 underline-offset-2 hover:text-slate-900 hover:underline"
            >
              {showAdvanced
                ? "Masquer les options d'indexation pgvector & RabbitMQ"
                : "Afficher les options d'indexation pgvector & RabbitMQ (optionnel)"}
            </button>

            {showAdvanced && (
              <div className="mt-3 grid grid-cols-1 gap-3 rounded-xl border border-slate-200 bg-slate-50 p-4 sm:grid-cols-3">
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">
                    ID Document (pgvector)
                  </label>
                  <input
                    type="number"
                    min={1}
                    value={documentId}
                    onChange={(e) => setDocumentId(e.target.value)}
                    placeholder="Ex: 101"
                    className="w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">
                    ID Appel d&apos;Offres
                  </label>
                  <input
                    type="number"
                    min={1}
                    value={appelOffreId}
                    onChange={(e) => setAppelOffreId(e.target.value)}
                    placeholder="Ex: 12"
                    className="w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
                  />
                </div>
                <div>
                  <label className="mb-1 block text-xs font-medium text-slate-700">
                    Référence AO
                  </label>
                  <input
                    type="text"
                    value={reference}
                    onChange={(e) => setReference(e.target.value)}
                    placeholder="Ex: AO-2026-001"
                    className="w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
                  />
                </div>
                <label className="inline-flex cursor-pointer items-center gap-2 text-xs text-slate-700 sm:col-span-3">
                  <input
                    type="checkbox"
                    checked={publishEvent}
                    onChange={(e) => setPublishEvent(e.target.checked)}
                    className="h-3.5 w-3.5 rounded border-slate-300"
                  />
                  <span>
                    Publier aussi le résultat sur la file RabbitMQ{" "}
                    <code className="rounded bg-slate-200 px-1 py-0.5">
                      ao.analysis.completed
                    </code>
                  </span>
                </label>
              </div>
            )}
          </div>

          {error && (
            <div className="flex items-start gap-2.5 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{error}</span>
            </div>
          )}

          <div className="flex justify-end">
            <button
              type="submit"
              disabled={loading || !selectedFile}
              className="inline-flex items-center gap-2 rounded-lg bg-amber-500 px-5 py-2.5 text-sm font-semibold text-slate-950 transition hover:bg-amber-400 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {loading ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" />
                  <span>Analyse en cours...</span>
                </>
              ) : (
                <>
                  <FileSearch className="h-4 w-4" />
                  <span>Lancer l&apos;analyse IA</span>
                </>
              )}
            </button>
          </div>
        </form>
      </section>

      {result && (
        <div className="space-y-6">
          <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex flex-wrap items-center gap-2">
                <span className="inline-flex items-center gap-1.5 rounded-full bg-emerald-100 px-3 py-1 text-xs font-semibold text-emerald-800">
                  <CheckCircle2 className="h-3.5 w-3.5" />
                  Analyse terminée
                </span>
                {result.type_document && (
                  <span className="rounded-full bg-slate-100 px-3 py-1 text-xs font-semibold text-slate-700">
                    Type : {result.type_document}
                  </span>
                )}
                <span
                  className={`inline-flex items-center gap-1 rounded-full px-3 py-1 text-xs font-semibold ${
                    result.ocr_applique
                      ? "bg-amber-100 text-amber-800"
                      : "bg-sky-100 text-sky-800"
                  }`}
                >
                  <ScanLine className="h-3.5 w-3.5" />
                  {result.ocr_applique
                    ? `OCR appliqué (${result.langues_ocr ?? "fra+ara"})`
                    : `PDF natif (${result.methode_extraction})`}
                </span>
                <span className="rounded-full bg-slate-100 px-3 py-1 text-xs font-medium text-slate-600">
                  {result.nombre_pages} page{result.nombre_pages > 1 ? "s" : ""}
                </span>
              </div>

              <div className="flex items-center gap-2 text-xs">
                <Database className="h-4 w-4 text-slate-400" />
                {result.embedding?.stored ? (
                  <span className="font-semibold text-emerald-700">
                    pgvector : {result.embedding.chunks_count} vecteur(s) stocké(s) (
                    {result.embedding.dimension}D)
                  </span>
                ) : (
                  <span className="text-slate-500">
                    Vecteur {result.embedding?.dimension ?? 384}D généré
                    {result.embedding?.warning ? ` — ${result.embedding.warning}` : ""}
                  </span>
                )}
              </div>
            </div>
          </section>

          {result.clauses_eliminatoires && result.clauses_eliminatoires.length > 0 && (
            <section className="rounded-2xl border border-red-200 bg-red-50/70 p-5 shadow-sm">
              <div className="flex items-center gap-2 text-sm font-semibold text-red-900">
                <AlertTriangle className="h-4 w-4 text-red-600" />
                <h2>Clauses éliminatoires détectées</h2>
              </div>
              <ul className="mt-3 space-y-1.5">
                {result.clauses_eliminatoires.map((clause, idx) => (
                  <li
                    key={`${clause}-${idx}`}
                    className="rounded-lg bg-white/80 px-3 py-2 text-xs font-medium text-red-900"
                  >
                    {clause}
                  </li>
                ))}
              </ul>
            </section>
          )}

          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="flex items-center gap-2 text-sm font-semibold text-slate-900">
                <Calendar className="h-4 w-4 text-amber-600" />
                <h2>Date limite &amp; Délai</h2>
              </div>
              <p className="mt-3 text-lg font-bold text-slate-900">
                {formatDeadline(result.date_limite_depot)}
              </p>
              {result.date_limite_brute && (
                <p className="mt-1 text-xs text-slate-500">
                  Mention détectée : {result.date_limite_brute}
                </p>
              )}
              <div className="mt-3 flex flex-wrap items-center gap-2">
                {result.reference && (
                  <span className="rounded bg-slate-100 px-2 py-0.5 font-mono text-xs text-slate-700">
                    Réf : {result.reference}
                  </span>
                )}
                {result.delai_execution && (
                  <span className="inline-flex items-center gap-1 rounded bg-amber-100 px-2 py-0.5 text-xs font-medium text-amber-900">
                    <Clock className="h-3 w-3" />
                    Délai : {result.delai_execution}
                  </span>
                )}
              </div>
            </div>

            <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="flex items-center gap-2 text-sm font-semibold text-slate-900">
                <Coins className="h-4 w-4 text-amber-600" />
                <h2>Capacité financière demandée</h2>
              </div>
              <dl className="mt-3 grid grid-cols-1 gap-2 text-sm sm:grid-cols-3">
                <div className="rounded-lg bg-slate-50 p-2.5">
                  <dt className="text-xs text-slate-500">CA minimum</dt>
                  <dd className="mt-0.5 font-semibold text-slate-900">
                    {formatMad(result.capacite_financiere?.chiffre_affaires_min)}
                  </dd>
                </div>
                <div className="rounded-lg bg-slate-50 p-2.5">
                  <dt className="text-xs text-slate-500">Caution provisoire</dt>
                  <dd className="mt-0.5 font-semibold text-slate-900">
                    {formatMad(result.capacite_financiere?.caution_provisoire)}
                  </dd>
                </div>
                <div className="rounded-lg bg-slate-50 p-2.5">
                  <dt className="text-xs text-slate-500">Estimation coût</dt>
                  <dd className="mt-0.5 font-semibold text-slate-900">
                    {formatMad(result.capacite_financiere?.estimation_cout)}
                  </dd>
                </div>
              </dl>
            </div>
          </div>

          <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
            <section className="flex flex-col justify-between rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div>
                <div className="flex items-center justify-between gap-2">
                  <div className="flex items-center gap-2 text-sm font-semibold text-slate-900">
                    <Award className="h-4 w-4 text-amber-600" />
                    <h2>Qualifications requises</h2>
                  </div>
                  <span className="text-[11px] text-slate-400">Vérifiable</span>
                </div>
                {result.qualifications_requises.length > 0 ? (
                  <ul className="mt-3 space-y-2">
                    {result.qualifications_requises.map((item, idx) => (
                      <li
                        key={`${item}-${idx}`}
                        className="flex items-start justify-between gap-2 rounded-lg bg-amber-50 px-3 py-2 text-xs font-medium text-amber-950"
                      >
                        <span>{item}</span>
                        <button
                          type="button"
                          onClick={() => removeListItem("qualifications_requises", idx)}
                          title="Retirer"
                          className="shrink-0 text-amber-700/60 hover:text-red-600"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p className="mt-3 text-xs text-slate-500">
                    Aucune qualification spécifique détectée.
                  </p>
                )}
              </div>
              <div className="mt-3 flex gap-1.5 border-t border-slate-100 pt-3">
                <input
                  type="text"
                  value={newQualif}
                  onChange={(e) => setNewQualif(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === "Enter") {
                      e.preventDefault();
                      addListItem("qualifications_requises", newQualif, () =>
                        setNewQualif("")
                      );
                    }
                  }}
                  placeholder="Ajouter une qualification..."
                  className="w-full rounded-lg border border-slate-200 px-2.5 py-1 text-xs focus:border-amber-500 focus:outline-none"
                />
                <button
                  type="button"
                  onClick={() =>
                    addListItem("qualifications_requises", newQualif, () =>
                      setNewQualif("")
                    )
                  }
                  className="rounded-lg bg-slate-100 px-2 py-1 text-slate-700 hover:bg-slate-200"
                  title="Ajouter"
                >
                  <Plus className="h-3.5 w-3.5" />
                </button>
              </div>
            </section>

            <section className="flex flex-col justify-between rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div>
                <div className="flex items-center justify-between gap-2">
                  <div className="flex items-center gap-2 text-sm font-semibold text-slate-900">
                    <Wrench className="h-4 w-4 text-amber-600" />
                    <h2>Exigences techniques</h2>
                  </div>
                  <span className="text-[11px] text-slate-400">Vérifiable</span>
                </div>
                {result.exigences_techniques.length > 0 ? (
                  <ul className="mt-3 space-y-2">
                    {result.exigences_techniques.map((item, idx) => (
                      <li
                        key={`${item}-${idx}`}
                        className="flex items-start justify-between gap-2 rounded-lg bg-slate-50 px-3 py-2 text-xs text-slate-700"
                      >
                        <span>{item}</span>
                        <button
                          type="button"
                          onClick={() => removeListItem("exigences_techniques", idx)}
                          title="Retirer"
                          className="shrink-0 text-slate-400 hover:text-red-600"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p className="mt-3 text-xs text-slate-500">
                    Aucune exigence technique extraite.
                  </p>
                )}
              </div>
              <div className="mt-3 flex gap-1.5 border-t border-slate-100 pt-3">
                <input
                  type="text"
                  value={newTech}
                  onChange={(e) => setNewTech(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === "Enter") {
                      e.preventDefault();
                      addListItem("exigences_techniques", newTech, () =>
                        setNewTech("")
                      );
                    }
                  }}
                  placeholder="Ajouter une exigence..."
                  className="w-full rounded-lg border border-slate-200 px-2.5 py-1 text-xs focus:border-amber-500 focus:outline-none"
                />
                <button
                  type="button"
                  onClick={() =>
                    addListItem("exigences_techniques", newTech, () =>
                      setNewTech("")
                    )
                  }
                  className="rounded-lg bg-slate-100 px-2 py-1 text-slate-700 hover:bg-slate-200"
                  title="Ajouter"
                >
                  <Plus className="h-3.5 w-3.5" />
                </button>
              </div>
            </section>

            <section className="flex flex-col justify-between rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div>
                <div className="flex items-center justify-between gap-2">
                  <div className="flex items-center gap-2 text-sm font-semibold text-slate-900">
                    <ClipboardList className="h-4 w-4 text-amber-600" />
                    <h2>Pièces administratives exigées</h2>
                  </div>
                  <span className="text-[11px] text-slate-400">Vérifiable</span>
                </div>
                {result.pieces_administratives.length > 0 ? (
                  <ul className="mt-3 space-y-2">
                    {result.pieces_administratives.map((piece, idx) => (
                      <li
                        key={`${piece}-${idx}`}
                        className="flex items-start justify-between gap-2 rounded-lg bg-slate-50 px-3 py-2 text-xs text-slate-800"
                      >
                        <div className="flex items-start gap-2">
                          <CheckCircle2 className="mt-0.5 h-3.5 w-3.5 shrink-0 text-emerald-600" />
                          <span>{piece}</span>
                        </div>
                        <button
                          type="button"
                          onClick={() => removeListItem("pieces_administratives", idx)}
                          title="Retirer"
                          className="shrink-0 text-slate-400 hover:text-red-600"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p className="mt-3 text-xs text-slate-500">
                    Aucune pièce administrative détectée.
                  </p>
                )}
              </div>
              <div className="mt-3 flex gap-1.5 border-t border-slate-100 pt-3">
                <input
                  type="text"
                  value={newPiece}
                  onChange={(e) => setNewPiece(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === "Enter") {
                      e.preventDefault();
                      addListItem("pieces_administratives", newPiece, () =>
                        setNewPiece("")
                      );
                    }
                  }}
                  placeholder="Ajouter une pièce..."
                  className="w-full rounded-lg border border-slate-200 px-2.5 py-1 text-xs focus:border-amber-500 focus:outline-none"
                />
                <button
                  type="button"
                  onClick={() =>
                    addListItem("pieces_administratives", newPiece, () =>
                      setNewPiece("")
                    )
                  }
                  className="rounded-lg bg-slate-100 px-2 py-1 text-slate-700 hover:bg-slate-200"
                  title="Ajouter"
                >
                  <Plus className="h-3.5 w-3.5" />
                </button>
              </div>
            </section>
          </div>

          <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-100 pb-3">
              <div className="flex flex-wrap items-center gap-2">
                <button
                  type="button"
                  onClick={() => setActiveTab("text")}
                  className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-semibold transition ${
                    activeTab === "text"
                      ? "bg-slate-900 text-white"
                      : "bg-slate-100 text-slate-700 hover:bg-slate-200"
                  }`}
                >
                  <FileText className="h-3.5 w-3.5" />
                  <span>Texte extrait</span>
                </button>
                <button
                  type="button"
                  onClick={() => setActiveTab("json")}
                  className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-semibold transition ${
                    activeTab === "json"
                      ? "bg-slate-900 text-white"
                      : "bg-slate-100 text-slate-700 hover:bg-slate-200"
                  }`}
                >
                  <Code2 className="h-3.5 w-3.5" />
                  <span>JSON structuré</span>
                </button>
                <button
                  type="button"
                  onClick={() => setActiveTab("matching")}
                  className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-semibold transition ${
                    activeTab === "matching"
                      ? "bg-slate-900 text-white"
                      : "bg-slate-100 text-slate-700 hover:bg-slate-200"
                  }`}
                >
                  <CheckCircle2 className="h-3.5 w-3.5" />
                  <span>JSON Matching (vérifié)</span>
                </button>
              </div>

              {(activeTab === "json" || activeTab === "matching") && (
                <button
                  type="button"
                  onClick={() =>
                    handleCopy(
                      activeTab,
                      activeTab === "matching"
                        ? buildMatchingPayload(result)
                        : result
                    )
                  }
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
                >
                  {copiedKey === activeTab ? (
                    <>
                      <Check className="h-3.5 w-3.5 text-emerald-600" />
                      <span>Copié</span>
                    </>
                  ) : (
                    <>
                      <Copy className="h-3.5 w-3.5" />
                      <span>Copier le JSON</span>
                    </>
                  )}
                </button>
              )}
            </div>

            {activeTab === "text" ? (
              <pre
                dir="auto"
                className="mt-4 max-h-96 overflow-y-auto whitespace-pre-wrap rounded-xl bg-slate-50 p-4 font-sans text-xs leading-relaxed text-slate-800"
              >
                {result.texte_extrait || "Aucun texte extrait."}
              </pre>
            ) : (
              <pre className="mt-4 max-h-96 overflow-auto rounded-xl bg-slate-950 p-4 font-mono text-xs leading-relaxed text-emerald-300">
                {JSON.stringify(
                  activeTab === "matching"
                    ? buildMatchingPayload(result)
                    : result,
                  null,
                  2
                )}
              </pre>
            )}
          </section>
        </div>
      )}

      <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex items-center gap-2 text-sm font-semibold text-slate-900">
          <Database className="h-4 w-4 text-amber-600" />
          <h2>Recherche sémantique des AO indexés (pgvector)</h2>
        </div>
        <p className="mt-1 text-xs text-slate-500">
          Interrogez les documents d&apos;appels d&apos;offres stockés dans PostgreSQL
          par similarité vectorielle cosinus.
        </p>

        <form onSubmit={handleSemanticSearch} className="mt-3 flex gap-2">
          <div className="relative flex-1">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Ex: Construction bâtiment béton armé Secteur A Classe 1..."
              className="w-full rounded-lg border border-slate-300 py-2 pl-9 pr-3 text-sm focus:border-amber-500 focus:outline-none focus:ring-2 focus:ring-amber-200"
            />
          </div>
          <button
            type="submit"
            disabled={searching || !searchQuery.trim()}
            className="inline-flex items-center gap-2 rounded-lg bg-slate-900 px-4 py-2 text-sm font-semibold text-white transition hover:bg-slate-800 disabled:opacity-50"
          >
            {searching ? (
              <Loader2 className="h-4 w-4 animate-spin" />
            ) : (
              <Search className="h-4 w-4" />
            )}
            <span>Rechercher</span>
          </button>
        </form>

        {searchError && (
          <div className="mt-3 rounded-lg border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-800">
            {searchError}
          </div>
        )}

        {searchResults && (
          <div className="mt-4 space-y-2">
            {searchResults.length === 0 ? (
              <p className="text-xs text-slate-500">
                Aucun document similaire trouvé dans pgvector.
              </p>
            ) : (
              searchResults.map((match) => (
                <div
                  key={`${match.document_id}-${match.chunk_index}`}
                  className="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs"
                >
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex items-center gap-2 font-semibold text-slate-800">
                      <span>{match.nom_fichier ?? `Document #${match.document_id}`}</span>
                      {match.document_type && (
                        <span className="rounded bg-slate-200 px-1.5 py-0.5 text-[11px]">
                          {match.document_type}
                        </span>
                      )}
                    </div>
                    <span className="rounded-full bg-emerald-100 px-2.5 py-0.5 font-semibold text-emerald-800">
                      {(match.similarity * 100).toFixed(1)} % similaire
                    </span>
                  </div>
                  <p className="mt-1.5 line-clamp-2 text-slate-600">{match.contenu}</p>
                </div>
              ))
            )}
          </div>
        )}
      </section>
    </div>
  );
}

export default AnalyseIA;
