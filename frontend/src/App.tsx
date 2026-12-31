import { BrowserRouter, Route, Routes } from "react-router-dom";
import { Layout } from "./components/Layout";
import { AnalyseIA } from "./pages/AnalyseIA";
import { AppelsOffresPage } from "./pages/AppelsOffresPage";
import { ChecklistPage } from "./pages/ChecklistPage";
import { DashboardPage } from "./pages/DashboardPage";
import { EntrepriseProfilPage } from "./pages/EntrepriseProfilPage";
import { MatchingPage } from "./pages/MatchingPage";
import { NotificationsPage } from "./pages/NotificationsPage";

export function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route element={<Layout />}>
          <Route path="/" element={<DashboardPage />} />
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
