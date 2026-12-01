import type { ReactNode } from 'react';

export function SectionHeading({ children, aside }: { children: string; aside?: ReactNode }) {
  return (
    <div className="mb-10 flex flex-wrap items-end justify-between gap-4 sm:mb-14">
      <h2 className="max-w-2xl text-3xl font-extrabold leading-[1.1] tracking-tight text-neutral-900 sm:text-[2.6rem]">
        {children}
      </h2>
      {aside}
    </div>
  );
}
