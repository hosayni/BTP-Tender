import { keycloak } from "../auth/keycloak";
import type {
  DocumentEntreprise,
  DocumentEntreprisePayload,
  Entreprise,
  EntreprisePayload,
  RenouvelerDocumentPayload,
  Utilisateur,
  UtilisateurPayload,
} from "../types/entreprise";

export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? "/api";

export type AuthTokenProvider = () => string | null;

let tokenProvider: AuthTokenProvider = () => keycloak.token ?? null;

/**
 * Enregistre le fournisseur centralisé de jeton JWT (Keycloak OIDC).
 */
export function registerAuthTokenProvider(provider: AuthTokenProvider): void {
  tokenProvider = provider;
}

registerAuthTokenProvider(() => keycloak.token ?? null);

export function buildApiHeaders(includeJsonContentType = false): Record<string, string> {
  const headers: Record<string, string> = {
    Accept: "application/json",
  };
  if (includeJsonContentType) {
    headers["Content-Type"] = "application/json";
  }
  const token = tokenProvider();
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }
  return headers;
}

export async function parseApiError(response: Response, fallbackMessage: string): Promise<Error> {
  if (response.status === 401) {
    return new Error(
      "Authentification requise (401) : aucun jeton JWT valide n'est fourni par le client Keycloak."
    );
  }
  if (response.status === 403) {
    return new Error(
      "Accès refusé (403) : vos permissions ou votre périmètre entreprise ne permettent pas cette action."
    );
  }

  try {
    const body = (await response.json()) as {
      message?: string;
      details?: Record<string, string>;
    };
    if (body.details && Object.keys(body.details).length > 0) {
      const detailText = Object.entries(body.details)
        .map(([field, msg]) => `${field}: ${msg}`)
        .join(" | ");
      return new Error(`${body.message ?? fallbackMessage} (${detailText})`);
    }
    if (body.message) {
      return new Error(body.message);
    }
  } catch {
    // Ignore JSON parse failure and fall back to status message
  }

  return new Error(`${fallbackMessage} (HTTP ${response.status})`);
}

export async function fetchEntreprises(): Promise<Entreprise[]> {
  const response = await fetch(`${API_BASE_URL}/entreprises`, {
    headers: buildApiHeaders(),
  });
  if (!response.ok) {
    throw await parseApiError(response, "Impossible de charger les entreprises");
  }
  return response.json() as Promise<Entreprise[]>;
}

export async function fetchEntrepriseById(id: number): Promise<Entreprise> {
  const response = await fetch(`${API_BASE_URL}/entreprises/${id}`, {
    headers: buildApiHeaders(),
  });
  if (!response.ok) {
    throw await parseApiError(response, "Impossible de charger le profil entreprise");
  }
  return response.json() as Promise<Entreprise>;
}

export async function createEntreprise(payload: EntreprisePayload): Promise<Entreprise> {
  const response = await fetch(`${API_BASE_URL}/entreprises`, {
    method: "POST",
    headers: buildApiHeaders(true),
    body: JSON.stringify(payload),
  });
  if (!response.ok) {
    throw await parseApiError(response, "Impossible de créer l'entreprise");
  }
  return response.json() as Promise<Entreprise>;
}

export async function updateEntreprise(
  id: number,
  payload: EntreprisePayload
): Promise<Entreprise> {
  const response = await fetch(`${API_BASE_URL}/entreprises/${id}`, {
    method: "PUT",
    headers: buildApiHeaders(true),
    body: JSON.stringify(payload),
  });
  if (!response.ok) {
    throw await parseApiError(response, "Impossible de mettre à jour l'entreprise");
  }
  return response.json() as Promise<Entreprise>;
}

export async function fetchDocumentsEntreprise(
  entrepriseId: number,
  validesUniquement = false
): Promise<DocumentEntreprise[]> {
  const query = validesUniquement ? "?validesUniquement=true" : "";
  const response = await fetch(`${API_BASE_URL}/entreprises/${entrepriseId}/documents${query}`, {
    headers: buildApiHeaders(),
  });
  if (!response.ok) {
    throw await parseApiError(response, "Impossible de charger les documents de l'entreprise");
  }
  return response.json() as Promise<DocumentEntreprise[]>;
}

export async function addDocumentEntreprise(
  entrepriseId: number,
  payload: DocumentEntreprisePayload
): Promise<DocumentEntreprise> {
  const response = await fetch(`${API_BASE_URL}/entreprises/${entrepriseId}/documents`, {
    method: "POST",
    headers: buildApiHeaders(true),
    body: JSON.stringify(payload),
  });
  if (!response.ok) {
    throw await parseApiError(response, "Impossible d'ajouter le document");
  }
  return response.json() as Promise<DocumentEntreprise>;
}

export async function renouvelerDocumentEntreprise(
  entrepriseId: number,
  docId: number,
  payload: RenouvelerDocumentPayload
): Promise<DocumentEntreprise> {
  const response = await fetch(
    `${API_BASE_URL}/entreprises/${entrepriseId}/documents/${docId}/renouveler`,
    {
      method: "PATCH",
      headers: buildApiHeaders(true),
      body: JSON.stringify(payload),
    }
  );
  if (!response.ok) {
    throw await parseApiError(response, "Impossible de renouveler le document");
  }
  return response.json() as Promise<DocumentEntreprise>;
}

export async function deleteDocumentEntreprise(
  entrepriseId: number,
  docId: number
): Promise<void> {
  const response = await fetch(`${API_BASE_URL}/entreprises/${entrepriseId}/documents/${docId}`, {
    method: "DELETE",
    headers: buildApiHeaders(),
  });
  if (!response.ok) {
    throw await parseApiError(response, "Impossible de supprimer le document");
  }
}

export async function fetchUtilisateursEntreprise(
  entrepriseId: number
): Promise<Utilisateur[]> {
  const response = await fetch(`${API_BASE_URL}/entreprises/${entrepriseId}/utilisateurs`, {
    headers: buildApiHeaders(),
  });
  if (!response.ok) {
    throw await parseApiError(response, "Impossible de charger les utilisateurs");
  }
  return response.json() as Promise<Utilisateur[]>;
}

export async function createUtilisateurEntreprise(
  entrepriseId: number,
  payload: UtilisateurPayload
): Promise<Utilisateur> {
  const response = await fetch(`${API_BASE_URL}/entreprises/${entrepriseId}/utilisateurs`, {
    method: "POST",
    headers: buildApiHeaders(true),
    body: JSON.stringify(payload),
  });
  if (!response.ok) {
    throw await parseApiError(response, "Impossible de créer l'utilisateur");
  }
  return response.json() as Promise<Utilisateur>;
}

export async function updateUtilisateurEntreprise(
  entrepriseId: number,
  userId: number,
  payload: UtilisateurPayload
): Promise<Utilisateur> {
  const response = await fetch(
    `${API_BASE_URL}/entreprises/${entrepriseId}/utilisateurs/${userId}`,
    {
      method: "PUT",
      headers: buildApiHeaders(true),
      body: JSON.stringify(payload),
    }
  );
  if (!response.ok) {
    throw await parseApiError(response, "Impossible de mettre à jour l'utilisateur");
  }
  return response.json() as Promise<Utilisateur>;
}
