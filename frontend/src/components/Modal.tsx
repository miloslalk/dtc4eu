import type { ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { Button } from './Button';

export function Modal({ title, open, onClose, children, footer }: {
  title: ReactNode;
  open: boolean;
  onClose: () => void;
  children: ReactNode;
  footer?: ReactNode;
}) {
  if (!open) return null;
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-neutral-900/30 p-4 backdrop-blur-sm" onClick={onClose}>
      <div className="flex max-h-[calc(100dvh-2rem)] w-full max-w-lg flex-col rounded-[var(--radius-lg)] bg-white shadow-float ring-1 ring-neutral-900/5 animate-page-in" onClick={(e) => e.stopPropagation()}>
        <div className="flex shrink-0 items-center justify-between px-6 pb-2 pt-5">
          <h2 className="text-lg font-bold tracking-tight text-neutral-900">{title}</h2>
          <button type="button" onClick={onClose} aria-label="Close"
            className="grid size-8 place-items-center rounded-lg text-lg text-neutral-400 transition-colors hover:bg-neutral-100 hover:text-neutral-700">
            ×
          </button>
        </div>
        <div className="overflow-y-auto px-6 py-4">{children}</div>
        {footer && <div className="flex shrink-0 justify-end gap-2 rounded-b-[var(--radius-lg)] border-t border-neutral-100 bg-neutral-50/80 px-6 py-3.5">{footer}</div>}
      </div>
    </div>
  );
}

export function ConfirmDialog({ title, message, open, onConfirm, onCancel, confirming }: {
  title: ReactNode;
  message: ReactNode;
  open: boolean;
  onConfirm: () => void;
  onCancel: () => void;
  confirming?: boolean;
}) {
  const { t } = useTranslation();
  return (
    <Modal
      title={title}
      open={open}
      onClose={onCancel}
      footer={
        <>
          <Button variant="ghost" onClick={onCancel}>{t('common.cancel')}</Button>
          <Button onClick={onConfirm} loading={confirming}>{t('common.confirm')}</Button>
        </>
      }
    >
      <p className="text-sm text-neutral-700">{message}</p>
    </Modal>
  );
}
