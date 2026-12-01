import { useTranslation } from 'react-i18next';

/**
 * The shared Likert control (spec T6: built first). Generic over the
 * questionnaire's scale bounds — DTCRO uses 1–4 with the v0.2 anchors
 * (1 Not at all … 4 Very much) passed via `anchors`. Sentence-long anchors
 * (ViVaCom 0–5) do not fit under the buttons: the chosen one is spelled out
 * below the row instead, and every button keeps its anchor as a tooltip.
 * Anchors outside min–max (ViVaCom 8 Disagree, 9 Not pertinent) are answers
 * that are recorded but not scored; they follow the scale, set apart.
 */
const SHORT_ANCHOR = 24;

export function LikertScale({ min, max, value, onChange, disabled, anchors }: {
  min: number;
  max: number;
  value: number | null;
  onChange: (value: number) => void;
  disabled?: boolean;
  anchors?: Record<number, string>;
}) {
  const { t } = useTranslation();
  const steps: number[] = [];
  for (let v = min; v <= max; v++) {
    steps.push(v);
  }
  const unscored = Object.keys(anchors ?? {}).map(Number).filter((v) => v < min || v > max)
    .sort((a, b) => a - b);
  steps.push(...unscored);
  const short = Object.values(anchors ?? {}).every((label) => label.length <= SHORT_ANCHOR);
  const chosen = value !== null ? anchors?.[value] : undefined;
  return (
    <div>
    <div role="radiogroup" className="flex flex-wrap gap-1.5">
      {steps.map((step) => {
        const selected = value === step;
        const anchor = anchors?.[step];
        const notScored = unscored.includes(step);
        return (
          <div key={step} className={`flex w-14 flex-col items-center gap-0.5 ${
            step === unscored[0] ? 'ml-3 border-l border-neutral-200 pl-3' : ''}`}>
            <button
              type="button"
              role="radio"
              aria-checked={selected}
              aria-label={anchor ? `${step} — ${anchor}` : String(step)}
              title={notScored ? `${anchor} (${t('common.notScored')})` : anchor}
              disabled={disabled}
              onClick={() => onChange(step)}
              className={`size-10 rounded-[10px] border text-sm font-bold transition-all duration-150
                focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-gold-500
                disabled:cursor-not-allowed disabled:opacity-60 ${
                  selected
                    ? 'border-blue-600 bg-blue-600 text-white shadow-lift'
                    : 'border-neutral-300 bg-white text-neutral-700 hover:border-blue-400 hover:bg-blue-50'
                } ${notScored && !selected ? 'border-dashed' : ''}`}
            >
              {step}
            </button>
            {anchor && short && (
              <span className={`text-center text-[10px] leading-tight ${
                selected ? 'font-semibold text-blue-700' : 'text-neutral-400'
              }`}>
                {anchor}
              </span>
            )}
          </div>
        );
      })}
    </div>
    {!short && chosen && (
      <p className="mt-1 text-xs font-medium text-blue-700">
        {value} = {chosen}{value !== null && unscored.includes(value) && ` (${t('common.notScored')})`}
      </p>
    )}
    </div>
  );
}
