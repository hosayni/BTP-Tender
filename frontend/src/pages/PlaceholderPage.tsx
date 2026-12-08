import { ArrowRight, Construction } from "lucide-react";
import { Link } from "react-router-dom";

interface PlaceholderPageProps {
  title: string;
  description: string;
}

export function PlaceholderPage({ title, description }: PlaceholderPageProps) {
  return (
    <div className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
      <div className="flex items-start gap-4">
        <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-xl bg-amber-100 text-amber-700">
          <Construction className="h-6 w-6" />
        </div>
        <div className="space-y-3">
          <h1 className="text-2xl font-bold text-slate-900">{title}</h1>
          <p className="max-w-2xl text-sm text-slate-600">{description}</p>
          <div className="pt-2">
            <Link
              to="/appels-offres"
              className="inline-flex items-center gap-2 rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white transition hover:bg-slate-800"
            >
              <span>Accéder aux Appels d'Offres</span>
              <ArrowRight className="h-4 w-4" />
            </Link>
          </div>
        </div>
      </div>
    </div>
  );
}
