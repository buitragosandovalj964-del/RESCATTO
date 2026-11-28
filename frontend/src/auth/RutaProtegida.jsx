import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { Esqueleto } from '../componentes/ui/Esqueleto.jsx';
import { useAuth } from './AuthContext.jsx';

/** Panel al que se envía a cada rol después de iniciar sesión. */
export function destinoPorRol(usuario) {
  if (usuario?.role === 'BUSINESS') return '/negocio';
  if (usuario?.role === 'ADMIN') return '/admin';
  return '/explorar';
}

/**
 * Protege rutas en la INTERFAZ (UX). La seguridad real está en el backend: aunque alguien
 * saltara esta ruta, la API respondería 401/403. Aquí solo evitamos mostrar pantallas inútiles.
 */
export default function RutaProtegida({ roles }) {
  const { estado, usuario } = useAuth();
  const ubicacion = useLocation();

  if (estado === 'cargando') {
    return (
      <div className="mx-auto max-w-3xl space-y-4 p-6" aria-busy="true" aria-label="Verificando sesión">
        <Esqueleto className="h-10 w-1/2" />
        <Esqueleto className="h-40 w-full" />
      </div>
    );
  }
  if (!usuario) {
    return <Navigate to="/ingresar" replace state={{ desde: ubicacion.pathname + ubicacion.search }} />;
  }
  if (roles && !roles.includes(usuario.role)) {
    return <Navigate to={destinoPorRol(usuario)} replace />;
  }
  return <Outlet />;
}
