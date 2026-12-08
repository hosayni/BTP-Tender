import { BrowserRouter, Route, Routes } from "react-router-dom";
import { Layout } from "./components/Layout";
import { AppelsOffresPage } from "./pages/AppelsOffresPage";
import { PlaceholderPage } from "./pages/PlaceholderPage";

export function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route element={<Layout />}>
          <Route
            path="/"
            element={
              <PlaceholderPage
                title="Dashboard BTP-Tender"
                description="Vue d'ensemble des appels d'offres suivis, scores de matching et échéances à venir."
              />
            }
          />
          <Route
            path="/entreprise"
            element={
              <PlaceholderPage
                title="Profil Entreprise"
                description="Gestion des qualifications, classifications BTP, chiffre d'affaires et références techniques."
              />
            }
          />
          <Route path="/appels-offres" element={<AppelsOffresPage />} />
          <Route
            path="/analyse-ia"
            element={
              <PlaceholderPage
                title="Analyse IA des Documents"
                description="Extraction OCR, résumé des clauses critiques du CPS et détection des pièces éliminatoires."
              />
            }
          />
          <Route
            path="/matching"
            element={
              <PlaceholderPage
                title="Matching Sémantique"
                description="Calcul de compatibilité vectorielle pgvector entre votre entreprise et les appels d'offres."
              />
            }
          />
          <Route
            path="/checklist"
            element={
              <PlaceholderPage
                title="Checklist de Soumission"
                description="Suivi du dossier administratif, technique et financier avant la date limite de dépôt."
              />
            }
          />
          <Route
            path="/notifications"
            element={
              <PlaceholderPage
                title="Notifications"
                description="Alertes de nouveaux appels d'offres pertinents et rappels d'échéances."
              />
            }
          />
        </Route>
      </Routes>
    </BrowserRouter>
  );
}

export default App;
