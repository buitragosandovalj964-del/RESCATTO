import { lazy, Suspense } from 'react';
import { BrowserRouter, Route, Routes } from 'react-router-dom';
import RutaProtegida from './auth/RutaProtegida.jsx';
import LayoutCliente from './componentes/layout/LayoutCliente.jsx';
import LayoutNegocio from './componentes/layout/LayoutNegocio.jsx';
import { Esqueleto } from './componentes/ui/Esqueleto.jsx';
import { ToastProvider } from './componentes/ui/Toasts.jsx';
import { NotificacionesProvider } from './hooks/NotificacionesContext.jsx';
import { UbicacionProvider } from './hooks/UbicacionContext.jsx';

// Carga diferida: cada pantalla se descarga solo cuando se visita (el primer paint es más liviano).
const Inicio = lazy(() => import('./paginas/Inicio.jsx'));
const Ingreso = lazy(() => import('./paginas/Ingreso.jsx'));
const Registro = lazy(() => import('./paginas/Registro.jsx'));
const Explorar = lazy(() => import('./paginas/Explorar.jsx'));
const DetalleProducto = lazy(() => import('./paginas/DetalleProducto.jsx'));
const MisReservas = lazy(() => import('./paginas/MisReservas.jsx'));
const Perfil = lazy(() => import('./paginas/Perfil.jsx'));
const Notificaciones = lazy(() => import('./paginas/Notificaciones.jsx'));
const PanelNegocio = lazy(() => import('./paginas/negocio/Panel.jsx'));
const MiNegocio = lazy(() => import('./paginas/negocio/MiNegocio.jsx'));
const Publicaciones = lazy(() => import('./paginas/negocio/Publicaciones.jsx'));
const FormularioPublicacion = lazy(() => import('./paginas/negocio/FormularioPublicacion.jsx'));
const ReservasNegocio = lazy(() => import('./paginas/negocio/ReservasNegocio.jsx'));
const NotificacionesNegocio = lazy(() => import('./paginas/Notificaciones.jsx'));
const NegociosAdmin = lazy(() => import('./paginas/admin/NegociosAdmin.jsx'));
const Impacto = lazy(() => import('./paginas/Impacto.jsx'));
const Metodologia = lazy(() => import('./paginas/Metodologia.jsx'));
const Legal = lazy(() => import('./paginas/Legal.jsx'));
const NoEncontrado = lazy(() => import('./paginas/NoEncontrado.jsx'));

function CargandoPagina() {
  return (
    <div className="mx-auto max-w-3xl space-y-4 p-6" aria-busy="true" aria-label="Cargando">
      <Esqueleto className="h-10 w-1/2" />
      <Esqueleto className="h-48 w-full" />
    </div>
  );
}

export default function App() {
  return (
    <BrowserRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
      <ToastProvider>
        <UbicacionProvider>
          <NotificacionesProvider>
          <Suspense fallback={<CargandoPagina />}>
            <Routes>
              <Route path="/" element={<Inicio />} />
              <Route path="/ingresar" element={<Ingreso />} />
              <Route path="/registro" element={<Registro />} />
              <Route element={<RutaProtegida roles={['BUSINESS']} />}>
                <Route element={<LayoutNegocio />}>
                  <Route path="/negocio" element={<PanelNegocio />} />
                  <Route path="/negocio/perfil" element={<MiNegocio />} />
                  <Route path="/negocio/publicaciones" element={<Publicaciones />} />
                  <Route path="/negocio/publicaciones/nueva" element={<FormularioPublicacion />} />
                  <Route path="/negocio/publicaciones/:id/editar" element={<FormularioPublicacion />} />
                  <Route path="/negocio/reservas" element={<ReservasNegocio />} />
                  <Route path="/negocio/notificaciones" element={<NotificacionesNegocio />} />
                </Route>
              </Route>
              <Route element={<RutaProtegida roles={['ADMIN']} />}>
                <Route path="/admin" element={<NegociosAdmin />} />
              </Route>
              <Route element={<LayoutCliente />}>
                <Route path="/explorar" element={<Explorar />} />
                <Route path="/producto/:id" element={<DetalleProducto />} />
                <Route path="/impacto" element={<Impacto />} />
                <Route path="/impacto/metodologia" element={<Metodologia />} />
                <Route path="/terminos" element={<Legal tipo="terminos" />} />
                <Route path="/privacidad" element={<Legal tipo="privacidad" />} />
                <Route element={<RutaProtegida roles={['CLIENT']} />}>
                  <Route path="/mis-reservas" element={<MisReservas />} />
                </Route>
                <Route element={<RutaProtegida />}>
                  <Route path="/perfil" element={<Perfil />} />
                  <Route path="/notificaciones" element={<Notificaciones />} />
                </Route>
                <Route path="*" element={<NoEncontrado />} />
              </Route>
            </Routes>
          </Suspense>
          </NotificacionesProvider>
        </UbicacionProvider>
      </ToastProvider>
    </BrowserRouter>
  );
}
