import i18n from 'i18next';
import { initReactI18next } from 'react-i18next';
import en from '../locales/en.json';

// English is bundled. The other interface languages are static JSON under
// public/locales/, fetched only when chosen, so they never weigh on the
// bundle. The others are machine drafts awaiting partner review (spec §9) —
// questionnaire item text always stays in the client's verbatim wording.
// Only the platform is translated; the public website stays English.
export const LANGUAGES = [
  { code: 'en', label: 'English' },
  { code: 'it', label: 'Italiano (draft)' },
  { code: 'sr-Latn', label: 'Srpski – latinica (draft)' },
  { code: 'pt', label: 'Português (draft)' },
  { code: 'lt', label: 'Lietuvių (draft)' },
  { code: 'tr', label: 'Türkçe (draft)' },
  { code: 'pl', label: 'Polski (draft)' },
];

const LAZY_LANGUAGES = new Set(LANGUAGES.map((lang) => lang.code).filter((code) => code !== 'en'));

async function ensureLoaded(lng: string) {
  if (!LAZY_LANGUAGES.has(lng) || i18n.hasResourceBundle(lng, 'translation')) return;
  try {
    const response = await fetch(`${import.meta.env.BASE_URL}locales/${lng}.json`);
    if (!response.ok) return;
    i18n.addResourceBundle(lng, 'translation', await response.json());
  } catch {
    // offline or missing file: i18next falls back to English
  }
}

function storedLanguage(): string {
  try {
    return localStorage.getItem('dtc4eu.lang') ?? 'en';
  } catch {
    return 'en';
  }
}

const initial = storedLanguage();

i18n.use(initReactI18next).init({
  resources: { en: { translation: en } },
  lng: 'en',
  fallbackLng: 'en',
  interpolation: { escapeValue: false },
});

// load the stored language's strings first, then switch, so the UI never shows raw keys
export const initialSwitch =
  initial !== 'en' ? ensureLoaded(initial).then(() => i18n.changeLanguage(initial)) : Promise.resolve();

/** Switches the interface language, fetching its strings on first use. */
export async function changeLanguage(lng: string) {
  // a later switch (e.g. the account's language) must not be overtaken by the start-up one
  await initialSwitch;
  await ensureLoaded(lng);
  await i18n.changeLanguage(lng);
}

export function isSupportedLanguage(lng: string | null | undefined): lng is string {
  return LANGUAGES.some((lang) => lang.code === lng);
}

const SIGNED_OUT_CHOICE_KEY = 'dtc4eu.langChosenSignedOut';

/** Marks a language picked on the sign-in screen: at the next sign-in it replaces the account's saved one. */
export function rememberSignedOutChoice() {
  try {
    localStorage.setItem(SIGNED_OUT_CHOICE_KEY, '1');
  } catch {
    // storage unavailable: the account's language wins at sign-in
  }
}

/** Whether a language was picked while signed out; clears the mark. */
export function takeSignedOutChoice(): boolean {
  try {
    const picked = localStorage.getItem(SIGNED_OUT_CHOICE_KEY) === '1';
    localStorage.removeItem(SIGNED_OUT_CHOICE_KEY);
    return picked;
  } catch {
    return false;
  }
}

i18n.on('languageChanged', (lng) => {
  try {
    localStorage.setItem('dtc4eu.lang', lng);
  } catch {
    // storage unavailable: the choice lasts for this page only
  }
  document.documentElement.lang = lng;
});

export default i18n;
