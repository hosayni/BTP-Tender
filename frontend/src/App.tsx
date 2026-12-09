import { BrowserRouter, Route, Routes } from "react-router-dom";
import { Layout } from "./components/Layout";
import { AppelsOffresPage } from "./pages/AppelsOffresPage";
import { EntrepriseProfilPage } from "./pages/EntrepriseProfilPage";
import { MatchingPage } from "./pages/MatchingPage";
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
          <Route path="/entreprise" element={<EntrepriseProfilPage />} />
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
          <Route path="/matching" element={<MatchingPage />} />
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
