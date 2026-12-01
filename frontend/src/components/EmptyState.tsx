import type { ReactNode } from 'react';

export function EmptyState({ message, action }: { message: ReactNode; action?: ReactNode }) {
  return (
    <div className="flex flex-col items-center gap-3 rounded-[var(--radius-md)] border border-dashed border-neutral-300 bg-white/60 px-6 py-14 text-center">
      <span aria-hidden className="grid size-11 place-items-center rounded-full bg-neutral-100 text-neutral-400">
        <svg viewBox="0 0 24 24" className="size-5" fill="none" stroke="currentColor" strokeWidth={1.8} strokeLinecap="round" strokeLinejoin="round"><path d="M4 7h16M4 12h10M4 17h6" /></svg>
      </span>
      <p className="text-sm text-neutral-500">{message}</p>
      {action}
    </div>
  );
}
