import { BrowserRouter, Route, Routes } from "react-router-dom";
import { Layout } from "./components/Layout";
import { AnalyseIA } from "./pages/AnalyseIA";
import { AppelsOffresPage } from "./pages/AppelsOffresPage";
import { ChecklistPage } from "./pages/ChecklistPage";
import { EntrepriseProfilPage } from "./pages/EntrepriseProfilPage";
import { MatchingPage } from "./pages/MatchingPage";
import { NotificationsPage } from "./pages/NotificationsPage";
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
          <Route path="/analyse-ia" element={<AnalyseIA />} />
          <Route path="/matching" element={<MatchingPage />} />
          <Route path="/checklist" element={<ChecklistPage />} />
          <Route path="/notifications" element={<NotificationsPage />} />
        </Route>
      </Routes>
    </BrowserRouter>
  );
}

export default App;
