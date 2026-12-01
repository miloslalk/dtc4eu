import { lazy } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import { RequireAuth, RequireRole } from '../lib/auth';
import { CycleProvider } from '../lib/cycle';
import { AppShell } from './AppShell';
import { LoginPage } from '../features/auth/LoginPage';
import { ChangePasswordPage } from '../features/auth/ChangePasswordPage';
import { DashboardPage } from '../features/dashboard/DashboardPage';

// Sign-in, the forced password change and the landing dashboard load with the app;
// every other page is its own chunk, fetched on first visit (AppShell's Suspense).
const UsersPage = lazy(() => import('../features/admin/UsersPage').then((m) => ({ default: m.UsersPage })));
const CyclesPage = lazy(() => import('../features/admin/CyclesPage').then((m) => ({ default: m.CyclesPage })));
const FacilitiesPage = lazy(() =>
  import('../features/facilities/FacilitiesPage').then((m) => ({ default: m.FacilitiesPage })));
const FacilityDetailPage = lazy(() =>
  import('../features/facilities/FacilityDetailPage').then((m) => ({ default: m.FacilityDetailPage })));
const TernasPage = lazy(() => import('../features/ternas/TernasPage').then((m) => ({ default: m.TernasPage })));
const TernaBuilderPage = lazy(() =>
  import('../features/ternas/TernaBuilderPage').then((m) => ({ default: m.TernaBuilderPage })));
const AuditsPage = lazy(() => import('../features/audits/AuditsPage').then((m) => ({ default: m.AuditsPage })));
const QuestionnairesPage = lazy(() =>
  import('../features/questionnaires/QuestionnairesPage').then((m) => ({ default: m.QuestionnairesPage })));
const QuestionnaireDetailPage = lazy(() =>
  import('../features/questionnaires/QuestionnaireDetailPage').then((m) => ({ default: m.QuestionnaireDetailPage })));
const ResponsesPage = lazy(() =>
  import('../features/responses/ResponsesPage').then((m) => ({ default: m.ResponsesPage })));
const ResponseFillPage = lazy(() =>
  import('../features/responses/ResponseFillPage').then((m) => ({ default: m.ResponseFillPage })));
const RulesPage = lazy(() => import('../features/assignments/RulesPage').then((m) => ({ default: m.RulesPage })));
const MyQuestionnairesPage = lazy(() =>
  import('../features/assignments/MyQuestionnairesPage').then((m) => ({ default: m.MyQuestionnairesPage })));

export function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route
        path="/"
        element={
          <RequireAuth>
            <CycleProvider>
              <AppShell />
            </CycleProvider>
          </RequireAuth>
        }
      >
        <Route index element={<DashboardPage />} />
        <Route path="facilities" element={<FacilitiesPage />} />
        <Route path="facilities/:id" element={<FacilityDetailPage />} />
        <Route path="ternas" element={<TernasPage />} />
        <Route path="ternas/:id" element={<TernaBuilderPage />} />
        <Route path="audits" element={<AuditsPage />} />
        <Route
          path="questionnaires"
          element={
            <RequireRole roles={['ADMIN', 'SUPER_ADMIN']}>
              <QuestionnairesPage />
            </RequireRole>
          }
        />
        <Route
          path="questionnaires/:id"
          element={
            <RequireRole roles={['ADMIN', 'SUPER_ADMIN']}>
              <QuestionnaireDetailPage />
            </RequireRole>
          }
        />
        <Route path="responses" element={<ResponsesPage />} />
        <Route path="responses/:id" element={<ResponseFillPage />} />
        <Route path="my-questionnaires" element={<MyQuestionnairesPage />} />
        <Route path="account/password" element={<ChangePasswordPage />} />
        <Route
          path="admin/rules"
          element={
            <RequireRole roles={['ADMIN', 'SUPER_ADMIN', 'UPPER_COORDINATOR']}>
              <RulesPage />
            </RequireRole>
          }
        />
        <Route
          path="admin/users"
          element={
            <RequireRole roles={['ADMIN', 'SUPER_ADMIN']}>
              <UsersPage />
            </RequireRole>
          }
        />
        <Route
          path="admin/cycles"
          element={
            <RequireRole roles={['ADMIN', 'SUPER_ADMIN']}>
              <CyclesPage />
            </RequireRole>
          }
        />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  );
}
