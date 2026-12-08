import type {
  AppelOffre,
  AppelOffreFilters,
  CreateAppelOffrePayload,
} from "../types/appelOffre";

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? "/api";

export async function fetchAppelsOffres(
  filters: AppelOffreFilters = {}
): Promise<AppelOffre[]> {
  const params = new URLSearchParams();

  if (filters.secteur?.trim()) {
    params.set("secteur", filters.secteur.trim());
  }
  if (filters.localisation?.trim()) {
    params.set("localisation", filters.localisation.trim());
  }
  if (filters.motCle?.trim()) {
    params.set("motCle", filters.motCle.trim());
  }
  if (filters.ouvertUniquement) {
    params.set("ouvertUniquement", "true");
  }

  const queryString = params.toString();
  const url = `${API_BASE_URL}/appels-offres${queryString ? `?${queryString}` : ""}`;

  const response = await fetch(url, {
    headers: {
      Accept: "application/json",
    },
  });

  if (!response.ok) {
    throw new Error(`Erreur serveur (${response.status}) lors du chargement des appels d'offres.`);
  }

  return response.json() as Promise<AppelOffre[]>;
}

export async function createAppelOffre(
  payload: CreateAppelOffrePayload
): Promise<AppelOffre> {
  const response = await fetch(`${API_BASE_URL}/appels-offres`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Accept: "application/json",
    },
    body: JSON.stringify(payload),
  });

  if (!response.ok) {
    const errorText = await response.text();
    throw new Error(
      errorText || `Erreur serveur (${response.status}) lors de l'import de l'appel d'offres.`
    );
  }

  return response.json() as Promise<AppelOffre>;
}
