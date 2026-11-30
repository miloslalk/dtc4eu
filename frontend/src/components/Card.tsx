import type { ReactNode } from 'react';

/** White surface container; the `card` utility lives in styles/app.css. */
export function Card({ children, className = '' }: { children: ReactNode; className?: string }) {
  return <div className={`card ${className}`}>{children}</div>;
}

/** KPI tile for the dashboard: small label above a large value. */
export function StatCard({ label, children, accent = false }: { label: ReactNode; children: ReactNode; accent?: boolean }) {
  return (
    <div className="card relative overflow-hidden p-5">
      {accent && <span aria-hidden className="absolute inset-y-0 left-0 w-1 bg-gold-500" />}
      <div className="section-label">{label}</div>
      <div className="mt-3">{children}</div>
    </div>
  );
}
