import { lazy, Suspense } from 'react';
import { BrowserRouter, Route, Routes } from 'react-router-dom';
import LayoutCliente from './componentes/layout/LayoutCliente.jsx';
import { Esqueleto } from './componentes/ui/Esqueleto.jsx';
import { ToastProvider } from './componentes/ui/Toasts.jsx';
import { UbicacionProvider } from './hooks/UbicacionContext.jsx';

// Carga diferida: cada pantalla se descarga solo cuando se visita (el primer paint es más liviano).
const Inicio = lazy(() => import('./paginas/Inicio.jsx'));
const Ingreso = lazy(() => import('./paginas/Ingreso.jsx'));
const Registro = lazy(() => import('./paginas/Registro.jsx'));
const Explorar = lazy(() => import('./paginas/Explorar.jsx'));
const DetalleProducto = lazy(() => import('./paginas/DetalleProducto.jsx'));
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
          <Suspense fallback={<CargandoPagina />}>
            <Routes>
              <Route path="/" element={<Inicio />} />
              <Route path="/ingresar" element={<Ingreso />} />
              <Route path="/registro" element={<Registro />} />
              <Route element={<LayoutCliente />}>
                <Route path="/explorar" element={<Explorar />} />
                <Route path="/producto/:id" element={<DetalleProducto />} />
                <Route path="/terminos" element={<Legal tipo="terminos" />} />
                <Route path="/privacidad" element={<Legal tipo="privacidad" />} />
                <Route path="*" element={<NoEncontrado />} />
              </Route>
            </Routes>
          </Suspense>
        </UbicacionProvider>
      </ToastProvider>
    </BrowserRouter>
  );
}
