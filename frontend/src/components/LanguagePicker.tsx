import { useTranslation } from 'react-i18next';
import { changeLanguage, LANGUAGES } from '../lib/i18n';
import { Icon } from './icons';

/** Interface language switch: short codes in the top bar, full names where nobody is signed in yet. */
export function LanguagePicker({ fullNames = false }: { fullNames?: boolean }) {
  const { t, i18n } = useTranslation();
  return (
    <label className="relative flex items-center rounded-[10px] text-neutral-500 hover:bg-neutral-100">
      <Icon name="globe" className="pointer-events-none absolute left-2.5 size-4" />
      <select
        value={i18n.language}
        onChange={(e) => void changeLanguage(e.target.value)}
        className="cursor-pointer appearance-none bg-transparent py-1.5 pl-8 pr-2.5 text-sm font-semibold text-neutral-600
          focus:outline-none"
        aria-label={t('common.language')}
      >
        {LANGUAGES.map((lang) => (
          <option key={lang.code} value={lang.code} title={lang.label}>
            {fullNames ? lang.label : lang.code.split('-')[0].toUpperCase()}
          </option>
        ))}
      </select>
    </label>
  );
}
