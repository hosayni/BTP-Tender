export type StatutItemChecklist = "DISPONIBLE" | "MANQUANTE" | "EXPIREE" | "PRETE";

export type StatutDossier = "INCOMPLET" | "EN_COURS" | "PRET";

export interface ChecklistItem {
  id: number;
  nomPiece: string;
  statut: StatutItemChecklist;
  documentEntrepriseId: number | null;
}

export interface ChecklistDossier {
  id: number;
  entrepriseId: number;
  appelOffreId: number;
  dateCreation: string;
  tauxAvancement: number;
  statutDossier: StatutDossier;
  items: ChecklistItem[];
}

export interface GenererChecklistPayload {
  entrepriseId: number;
  appelOffreId: number;
  piecesExigees?: string[];
}
