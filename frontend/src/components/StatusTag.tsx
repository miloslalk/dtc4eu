import type { ReactNode } from 'react';

export type Tone = 'gold' | 'success' | 'info' | 'warning' | 'error' | 'neutral';

const tones: Record<Tone, string> = {
  gold: 'bg-gold-50 text-gold-900 ring-gold-300/60',
  success: 'bg-success-surface text-success ring-success/20',
  info: 'bg-info-surface text-info ring-info/20',
  warning: 'bg-warning-surface text-warning ring-warning/20',
  error: 'bg-error-surface text-error ring-error/20',
  neutral: 'bg-neutral-100 text-neutral-600 ring-neutral-300/60',
};

export function StatusTag({ tone = 'neutral', children }: { tone?: Tone; children: ReactNode }) {
  return (
    <span className={`inline-flex items-center whitespace-nowrap rounded-full px-2.5 py-0.5 text-xs font-semibold ring-1 ring-inset ${tones[tone]}`}>
      {children}
    </span>
  );
}
