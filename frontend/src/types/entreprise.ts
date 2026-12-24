export type RoleUtilisateur =
  | "ADMIN_PLATEFORME"
  | "ADMIN_ENTREPRISE"
  | "RESP_MARCHES"
  | "RESP_TECHNIQUE"
  | "RESP_ADMIN_FINANCIER";

export type StatutDocument = "VALIDE" | "EXPIRE" | "A_RENOUVELER" | "EN_ATTENTE";

export interface Entreprise {
  id: number;
  raisonSociale: string;
  secteurActivite: string;
  localisation: string;
  qualifications: string[];
  capaciteFinanciere: number | null;
  nombreDocumentsValides: number;
}

export interface EntreprisePayload {
  raisonSociale: string;
  secteurActivite: string;
  localisation: string;
  qualifications: string[];
  capaciteFinanciere: number | null;
}

export interface DocumentEntreprise {
  id: number;
  entrepriseId: number;
  typeDocument: string;
  fichierUrl: string;
  dateExpiration: string | null;
  statut: StatutDocument;
  expire: boolean;
}

export interface DocumentEntreprisePayload {
  typeDocument: string;
  fichierUrl: string;
  dateExpiration: string | null;
  statut?: StatutDocument;
}

export interface RenouvelerDocumentPayload {
  nouvelleUrl: string;
  nouvelleDateExpiration: string;
}

export interface Utilisateur {
  id: number;
  keycloakId: string;
  nom: string;
  email: string;
  role: RoleUtilisateur;
  entrepriseId: number | null;
}

export interface UtilisateurPayload {
  keycloakId: string;
  nom: string;
  email: string;
  role: Exclude<RoleUtilisateur, "ADMIN_PLATEFORME">;
}
