export interface DocumentAO {
  id: number;
  nomFichier: string;
  type: string;
  estScanne: boolean;
  texteExtrait?: string | null;
}

export interface AppelOffre {
  id: number;
  reference: string;
  objet: string;
  organisme: string;
  secteur: string;
  localisation: string;
  dateLimite: string;
  ouvert: boolean;
  documents: DocumentAO[];
}

export interface AppelOffreFilters {
  secteur?: string;
  localisation?: string;
  motCle?: string;
  ouvertUniquement?: boolean;
}

export interface CreateDocumentPayload {
  nomFichier: string;
  type: string;
  estScanne: boolean;
  texteExtrait?: string;
}

export interface CreateAppelOffrePayload {
  reference: string;
  objet: string;
  organisme: string;
  secteur: string;
  localisation: string;
  dateLimite: string;
  documents: CreateDocumentPayload[];
}
