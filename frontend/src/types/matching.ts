export type StatutCritere = "SATISFAIT" | "NON_SATISFAIT" | "INDISPONIBLE";

export type SourceExigences = "AUCUNE" | "SAISIE_MANUELLE" | "EXTRACTION_IA";

export interface ExigencesAOPayload {
  qualificationsRequises?: string[];
  capaciteFinanciereMin?: number | null;
  cautionProvisoire?: number | null;
  piecesExigees?: string[];
}

export interface CritereEvaluation {
  nomCritere: string;
  statut: StatutCritere;
  poidsMax: number;
  pointsObtenus: number;
  detail: string;
}

export interface ResultatMatching {
  id: number;
  entrepriseId: number;
  appelOffreId: number;
  appelOffreReference: string;
  scoreCompatibilite: number;
  tauxCouverture: number;
  scoreProvisoire: boolean;
  sourceExigences: SourceExigences;
  criteresSatisfaits: string[];
  criteresManquants: string[];
  criteresIndisponibles: string[];
  avertissements: string[];
  detailsEvaluation: CritereEvaluation[];
  dateAnalyse: string;
}
