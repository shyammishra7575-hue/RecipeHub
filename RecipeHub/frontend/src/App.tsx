import { lazy, Suspense } from 'react';
import { Routes, Route } from 'react-router-dom';
import { MainLayout } from './layouts/MainLayout';
import { ProtectedRoute, AdminRoute, GuestRoute } from './routes/guards';
import { Spinner } from './components/ui/Feedback';

// Named-export pages need the `.then` wrapper for React.lazy
const HomePage = lazy(() => import('./pages/HomePage').then(m => ({ default: m.HomePage })));
const ExplorePage = lazy(() => import('./pages/ExplorePage').then(m => ({ default: m.ExplorePage })));
const RecipeDetailPage = lazy(() => import('./pages/RecipeDetailPage').then(m => ({ default: m.RecipeDetailPage })));
const CreateRecipePage = lazy(() => import('./pages/CreateRecipePage').then(m => ({ default: m.CreateRecipePage })));
const EditRecipePage = lazy(() => import('./pages/EditRecipePage').then(m => ({ default: m.EditRecipePage })));
const LoginPage = lazy(() => import('./pages/LoginPage').then(m => ({ default: m.LoginPage })));
const RegisterPage = lazy(() => import('./pages/RegisterPage').then(m => ({ default: m.RegisterPage })));
const ProfilePage = lazy(() => import('./pages/ProfilePage').then(m => ({ default: m.ProfilePage })));
const PublicProfilePage = lazy(() => import('./pages/PublicProfilePage').then(m => ({ default: m.PublicProfilePage })));
const MyRecipesPage = lazy(() => import('./pages/MyRecipesPage').then(m => ({ default: m.MyRecipesPage })));
const FavoritesPage = lazy(() => import('./pages/FavoritesPage').then(m => ({ default: m.FavoritesPage })));
// Default-export pages
const NotificationsPage = lazy(() => import('./pages/NotificationsPage'));
const AiAssistantPage = lazy(() => import('./pages/AiAssistantPage'));
const AdminDashboardPage = lazy(() => import('./pages/AdminDashboardPage'));
const NotFoundPage = lazy(() => import('./pages/NotFoundPage'));

function PageLoader() {
  return <Spinner label="Loading page" />;
}

export default function App() {
  return (
    <Suspense fallback={<PageLoader />}>
      <Routes>
        <Route element={<MainLayout />}>
          {/* Public */}
          <Route index element={<HomePage />} />
          <Route path="explore" element={<ExplorePage />} />
          <Route path="recipes/new" element={
            <ProtectedRoute><CreateRecipePage /></ProtectedRoute>
          } />
          <Route path="recipes/:key/:slug?" element={<RecipeDetailPage />} />
          <Route path="recipes/:id/edit" element={
            <ProtectedRoute><EditRecipePage /></ProtectedRoute>
          } />
          <Route path="users/:id" element={<PublicProfilePage />} />
          <Route path="ai" element={<ProtectedRoute><AiAssistantPage /></ProtectedRoute>} />

          {/* Auth */}
          <Route path="login" element={
            <GuestRoute><LoginPage /></GuestRoute>
          } />
          <Route path="register" element={
            <GuestRoute><RegisterPage /></GuestRoute>
          } />

          {/* Protected */}
          <Route path="profile" element={
            <ProtectedRoute><ProfilePage /></ProtectedRoute>
          } />
          <Route path="my-recipes" element={
            <ProtectedRoute><MyRecipesPage /></ProtectedRoute>
          } />
          <Route path="favorites" element={
            <ProtectedRoute><FavoritesPage /></ProtectedRoute>
          } />
          <Route path="notifications" element={
            <ProtectedRoute><NotificationsPage /></ProtectedRoute>
          } />

          {/* Admin */}
          <Route path="admin" element={
            <AdminRoute><AdminDashboardPage /></AdminRoute>
          } />

          {/* 404 */}
          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Routes>
    </Suspense>
  );
}
