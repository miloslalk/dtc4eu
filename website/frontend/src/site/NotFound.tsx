import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { Container } from './components/Container';

export function NotFound() {
  const { t } = useTranslation();
  return (
    <Container className="py-32 text-center">
      <p className="text-7xl font-extrabold tracking-tighter text-blue-100">404</p>
      <h1 className="mt-4 text-3xl font-extrabold tracking-tight text-neutral-900">{t('site.notFoundTitle')}</h1>
      <p className="mt-2 text-neutral-600">{t('site.notFoundBody')}</p>
      <Link to="/" className="btn btn-primary mt-8">
        {t('site.backHome')}
      </Link>
    </Container>
  );
}
