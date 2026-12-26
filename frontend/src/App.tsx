import { BrowserRouter, Route, Routes } from "react-router-dom";
import { AuthProvider } from "./auth/AuthContext";
import { RoleGuard } from "./auth/RoleGuard";
import { Layout } from "./components/Layout";
import { AnalyseIA } from "./pages/AnalyseIA";
import { AppelsOffresPage } from "./pages/AppelsOffresPage";
import { EntrepriseProfilPage } from "./pages/EntrepriseProfilPage";
import { MatchingPage } from "./pages/MatchingPage";
import { PlaceholderPage } from "./pages/PlaceholderPage";
import type { RoleUtilisateur } from "./types/entreprise";

const ALL_ROLES: RoleUtilisateur[] = [
  "ADMIN_PLATEFORME",
  "ADMIN_ENTREPRISE",
  "RESP_MARCHES",
  "RESP_TECHNIQUE",
  "RESP_ADMIN_FINANCIER",
];

const AI_ANALYSIS_ROLES: RoleUtilisateur[] = [
  "ADMIN_PLATEFORME",
  "ADMIN_ENTREPRISE",
  "RESP_MARCHES",
  "RESP_TECHNIQUE",
];

export function App() {
  return (
    <AuthProvider>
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
                <RoleGuard allowedRoles={ALL_ROLES}>
                  <EntrepriseProfilPage />
                </RoleGuard>
              }
            />
            <Route
              path="/appels-offres"
              element={
                <RoleGuard allowedRoles={ALL_ROLES}>
                  <AppelsOffresPage />
                </RoleGuard>
              }
            />
            <Route
              path="/analyse-ia"
              element={
                <RoleGuard allowedRoles={AI_ANALYSIS_ROLES}>
                  <AnalyseIA />
                </RoleGuard>
              }
            />
            <Route
              path="/matching"
              element={
                <RoleGuard allowedRoles={ALL_ROLES}>
                  <MatchingPage />
                </RoleGuard>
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
    </AuthProvider>
  );
}

export default App;
