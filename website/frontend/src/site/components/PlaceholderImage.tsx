/**
 * Brand-styled stand-in rendered whenever a block has no media attached yet.
 * Keeps seeded placeholder pages presentable before real photos are uploaded.
 */
export function PlaceholderImage({ label = 'Image coming soon', className = '' }: {
  label?: string;
  className?: string;
}) {
  return (
    <div
      role="img"
      aria-label={label}
      className={`relative flex min-h-44 w-full items-center justify-center overflow-hidden rounded-[var(--radius-lg)]
        bg-blue-50 ${className}`}
    >
      <div aria-hidden className="hero-grid absolute inset-0" />
      <img src="/logo.png" alt="" aria-hidden className="relative size-20 object-contain opacity-40 mix-blend-multiply grayscale" />
    </div>
  );
}
