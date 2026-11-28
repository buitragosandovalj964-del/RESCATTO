import { BarChart3, LogOut, Package, Store, Ticket } from 'lucide-react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../../auth/AuthContext.jsx';
import CampanaNotificaciones from '../notificaciones/CampanaNotificaciones.jsx';
import Logo from './Logo.jsx';

const ENLACES = [
  { to: '/negocio', etiqueta: 'Panel', icono: BarChart3, fin: true },
  { to: '/negocio/publicaciones', etiqueta: 'Publicaciones', icono: Package },
  { to: '/negocio/reservas', etiqueta: 'Reservas', icono: Ticket },
  { to: '/negocio/perfil', etiqueta: 'Mi negocio', icono: Store },
];

/** Zona del negocio: panel lateral en escritorio y barra inferior en móvil. Distinta de la del cliente a propósito. */
export default function LayoutNegocio() {
  const { usuario, cerrarSesion } = useAuth();
  const navegar = useNavigate();
  const salir = async () => {
    await cerrarSesion();
    navegar('/');
  };

  return (
    <div className="min-h-dvh lg:grid lg:grid-cols-[17rem_minmax(0,1fr)]">
      <aside className="sticky top-0 hidden h-dvh flex-col justify-between bg-bosque-900 p-5 text-crema lg:flex">
        <div>
          <Logo claro to="/negocio" />
          <p className="mt-1 pl-0.5 text-xs font-bold uppercase tracking-wider text-hoja-300">Panel del negocio</p>
          <nav aria-label="Panel del negocio" className="mt-8 space-y-1">
            {ENLACES.map(({ to, etiqueta, icono: Icono, fin }) => (
              <NavLink key={to} to={to} end={fin}
                className={({ isActive }) => `flex min-h-12 items-center gap-3 rounded-control px-4 font-extrabold transition-colors duration-200 ${isActive ? 'bg-bosque-700 text-white' : 'text-hoja-200 hover:bg-bosque-800'}`}>
                <Icono className="size-5" aria-hidden="true" /> {etiqueta}
              </NavLink>
            ))}
          </nav>
        </div>
        <div className="space-y-2 border-t border-bosque-700 pt-4">
          <p className="truncate px-1 text-sm font-bold text-hoja-200">{usuario.fullName}</p>
          <button type="button" onClick={salir}
            className="flex min-h-11 w-full items-center gap-3 rounded-control px-4 font-extrabold text-hoja-200 transition-colors hover:bg-bosque-800">
            <LogOut className="size-5" aria-hidden="true" /> Cerrar sesión
          </button>
        </div>
      </aside>

      <div className="flex min-w-0 flex-col">
        <header className="sticky top-0 z-30 flex h-16 items-center justify-between gap-3 border-b border-arena-200 bg-crema/90 px-4 backdrop-blur sm:px-6">
          <div className="lg:hidden"><Logo to="/negocio" /></div>
          <p className="hidden font-display text-xl font-semibold text-bosque-900 lg:block">Hola, {usuario.fullName.split(' ')[0]}</p>
          <div className="flex items-center gap-1">
            <CampanaNotificaciones />
            <button type="button" onClick={salir} aria-label="Cerrar sesión"
              className="grid size-11 place-items-center rounded-full text-suave transition-colors hover:bg-arena-100 lg:hidden">
              <LogOut className="size-5" aria-hidden="true" />
            </button>
          </div>
        </header>

        <main className="flex-1 px-4 pb-28 pt-6 sm:px-6 lg:pb-10"><Outlet /></main>
      </div>

      <nav aria-label="Navegación del negocio"
        className="fixed inset-x-0 bottom-0 z-40 border-t border-arena-200 bg-crema/95 pb-[env(safe-area-inset-bottom)] backdrop-blur lg:hidden">
        <ul className="mx-auto grid max-w-lg grid-cols-4">
          {ENLACES.map(({ to, etiqueta, icono: Icono, fin }) => (
            <li key={to}>
              <NavLink to={to} end={fin}
                className={({ isActive }) => `flex min-h-16 flex-col items-center justify-center gap-0.5 text-xs font-extrabold ${isActive ? 'text-bosque-700' : 'text-suave'}`}>
                {({ isActive }) => (
                  <>
                    <span className={`grid h-8 w-14 place-items-center rounded-full transition-colors duration-200 ${isActive ? 'bg-hoja-200' : ''}`}>
                      <Icono className="size-5" aria-hidden="true" />
                    </span>
                    {etiqueta}
                  </>
                )}
              </NavLink>
            </li>
          ))}
        </ul>
      </nav>
    </div>
  );
}
