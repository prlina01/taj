import React from 'react';
import { Routes, Route, Navigate } from 'react-router-dom';
import { useAuth } from './context/AuthContext';
import AppLayout from './components/AppLayout';
import LoginPage from './pages/auth/LoginPage';
import ChangePasswordPage from './pages/auth/ChangePasswordPage';
import DashboardPage from './pages/DashboardPage';
import ManagerListPage from './pages/managers/ManagerListPage';
import ProductListPage from './pages/products/ProductListPage';
import FactoryListPage from './pages/factories/FactoryListPage';
import FactoryDetailPage from './pages/factories/FactoryDetailPage';

const ProtectedRoute: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { user, token } = useAuth();

  if (!token) {
    return <Navigate to="/login" replace />;
  }

  if (user?.mustChangePassword) {
    return <Navigate to="/change-password" replace />;
  }

  return <>{children}</>;
};

const SuperManagerRoute: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { isSuperManager } = useAuth();

  if (!isSuperManager) {
    return <Navigate to="/dashboard" replace />;
  }

  return <>{children}</>;
};

const App: React.FC = () => {
  const { token, user } = useAuth();

  return (
    <Routes>
      {/* Public routes */}
      <Route
        path="/login"
        element={token && !user?.mustChangePassword ? <Navigate to="/dashboard" replace /> : <LoginPage />}
      />

      {/* Change password (must be authenticated but may need password change) */}
      <Route
        path="/change-password"
        element={
          !token ? <Navigate to="/login" replace /> : <ChangePasswordPage />
        }
      />

      {/* Protected routes with layout */}
      <Route
        element={
          <ProtectedRoute>
            <AppLayout />
          </ProtectedRoute>
        }
      >
        <Route path="/dashboard" element={<DashboardPage />} />
        <Route path="/products" element={<ProductListPage />} />
        <Route path="/factories" element={<FactoryListPage />} />
        <Route path="/factories/:id" element={<FactoryDetailPage />} />
        <Route
          path="/managers"
          element={
            <SuperManagerRoute>
              <ManagerListPage />
            </SuperManagerRoute>
          }
        />
      </Route>

      {/* Default redirect */}
      <Route path="*" element={<Navigate to={token ? '/dashboard' : '/login'} replace />} />
    </Routes>
  );
};

export default App
