import type { ButtonHTMLAttributes, ReactNode } from 'react';

type Variant = 'primary' | 'secondary' | 'ghost' | 'danger';

const styles: Record<Variant, string> = {
  primary: 'bg-primary text-white shadow-soft hover:bg-primary-hover hover:shadow-lift disabled:bg-blue-300 disabled:shadow-none',
  secondary: 'bg-secondary text-[#3A2C00] shadow-soft hover:bg-secondary-hover disabled:bg-gold-200',
  ghost: 'bg-white text-neutral-800 border border-neutral-200 shadow-soft hover:border-neutral-300 hover:bg-neutral-50 disabled:text-neutral-400',
  danger: 'bg-error text-white shadow-soft hover:opacity-90 disabled:opacity-60',
};

interface Props extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: Variant;
  loading?: boolean;
  children: ReactNode;
}

export function Button({ variant = 'primary', loading = false, disabled, children, className = '', ...rest }: Props) {
  return (
    <button
      disabled={disabled || loading}
      className={`inline-flex items-center justify-center gap-2 rounded-[10px] px-4 py-2 text-sm font-semibold transition-all duration-150
        active:translate-y-px
        focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-gold-500
        disabled:cursor-not-allowed ${styles[variant]} ${className}`}
      {...rest}
    >
      {loading && (
        <span className="size-3.5 animate-spin rounded-full border-2 border-current border-t-transparent" />
      )}
      {children}
    </button>
  );
}
