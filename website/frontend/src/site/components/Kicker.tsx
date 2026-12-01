/** Small eyebrow line with the gold dot — the one gold accent per section. */
export function Kicker({ children, onDark = false }: { children: string; onDark?: boolean }) {
  return (
    <p className={`mb-4 inline-flex items-center gap-2 text-xs font-bold uppercase tracking-[0.18em] ${
      onDark ? 'text-blue-100' : 'text-blue-600'}`}>
      <span aria-hidden className="size-1.5 rounded-full bg-gold-500" />
      {children}
    </p>
  );
}
