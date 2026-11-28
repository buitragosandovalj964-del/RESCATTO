import { Compass, LogIn, LogOut, Map as IconoMapa, Ticket, User } from 'lucide-react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { destinoPorRol } from '../../auth/RutaProtegida.jsx';
import { useAuth } from '../../auth/AuthContext.jsx';
import Boton from '../ui/Boton.jsx';
import CampanaNotificaciones from '../notificaciones/CampanaNotificaciones.jsx';
import Logo from './Logo.jsx';

const ENLACES = [
  { to: '/explorar', etiqueta: 'Explorar', icono: Compass, fin: false },
  { to: '/explorar?vista=mapa', etiqueta: 'Mapa', icono: IconoMapa, vistaMapa: true },
  { to: '/mis-reservas', etiqueta: 'Mis reservas', icono: Ticket },
  { to: '/perfil', etiqueta: 'Perfil', icono: User },
];

const claseEnlaceEscritorio = ({ isActive }) =>
  `rounded-full px-4 py-2 text-sm font-extrabold transition-colors duration-200 ${
    isActive ? 'bg-hoja-100 text-bosque-800' : 'text-suave hover:text-bosque-800'
  }`;

/** Estructura de la zona de cliente: encabezado en escritorio y barra inferior en móvil (mobile-first). */
export default function LayoutCliente() {
  const { usuario, cerrarSesion } = useAuth();
  const navegar = useNavigate();
  const ubicacion = useLocation();
  const enVistaMapa = new URLSearchParams(ubicacion.search).get('vista') === 'mapa';

  const alCerrarSesion = async () => {
    await cerrarSesion();
    navegar('/');
  };

  const esCliente = !usuario || usuario.role === 'CLIENT';

  return (
    <div className="flex min-h-dvh flex-col">
      <a
        href="#contenido"
        className="sr-only focus:not-sr-only focus:absolute focus:left-4 focus:top-4 focus:z-[70] focus:rounded-control focus:bg-white focus:px-4 focus:py-2"
      >
        Saltar al contenido
      </a>

      <header className="sticky top-0 z-30 border-b border-arena-200 bg-crema/90 backdrop-blur">
        <div className="mx-auto flex h-16 max-w-7xl items-center justify-between gap-4 px-4 sm:px-6">
          <Logo />

          {esCliente && (
            <nav aria-label="Principal" className="hidden items-center gap-1 lg:flex">
              <NavLink to="/explorar" end className={claseEnlaceEscritorio}>
                Explorar
              </NavLink>
              <NavLink to="/impacto" className={claseEnlaceEscritorio}>
                Impacto
              </NavLink>
              {usuario && (
                <NavLink to="/mis-reservas" className={claseEnlaceEscritorio}>
                  Mis reservas
                </NavLink>
              )}
            </nav>
          )}

          <div className="flex items-center gap-2">
            {usuario ? (
              <>
                <CampanaNotificaciones />
                {!esCliente && (
                  <Boton to={destinoPorRol(usuario)} variante="suave" tamano="sm">
                    Ir a mi panel
                  </Boton>
                )}
                {esCliente && (
                  <Link
                    to="/perfil"
                    className="hidden items-center gap-2 rounded-full bg-hoja-100 py-1.5 pl-1.5 pr-4 text-sm font-extrabold text-bosque-800 sm:flex"
                  >
                    <span className="grid size-8 place-items-center rounded-full bg-bosque-700 text-white">
                      {usuario.fullName?.[0]?.toUpperCase()}
                    </span>
                    {usuario.fullName.split(' ')[0]}
                  </Link>
                )}
                <button
                  type="button"
                  onClick={alCerrarSesion}
                  aria-label="Cerrar sesión"
                  className="grid size-11 place-items-center rounded-full text-suave transition-colors hover:bg-arena-100"
                >
                  <LogOut className="size-5" aria-hidden="true" />
                </button>
              </>
            ) : (
              <>
                <Boton to="/ingresar" variante="fantasma" tamano="sm" icono={LogIn}>
                  Ingresar
                </Boton>
                <span className="hidden sm:block">
                  <Boton to="/registro" tamano="sm">
                    Crear cuenta
                  </Boton>
                </span>
              </>
            )}
          </div>
        </div>
      </header>

      <main id="contenido" className="flex-1 pb-24 lg:pb-0">
        <Outlet />
      </main>

      <footer className="hidden border-t border-arena-200 bg-arena-50 py-8 lg:block">
        <div className="mx-auto flex max-w-7xl items-center justify-between px-6 text-sm text-suave">
          <p>© 2026 RESCATTO · Proyecto de demostración con negocios ficticios.</p>
          <nav aria-label="Legal" className="flex gap-5 font-bold">
            <Link to="/impacto" className="hover:text-bosque-700">Impacto</Link>
            <Link to="/terminos" className="hover:text-bosque-700">Términos y responsabilidad</Link>
            <Link to="/privacidad" className="hover:text-bosque-700">Privacidad</Link>
          </nav>
        </div>
      </footer>

      {esCliente && (
        <nav
          aria-label="Navegación inferior"
          className="fixed inset-x-0 bottom-0 z-40 border-t border-arena-200 bg-crema/95 pb-[env(safe-area-inset-bottom)] backdrop-blur lg:hidden"
        >
          <ul className="mx-auto grid max-w-lg grid-cols-4">
            {ENLACES.map(({ to, etiqueta, icono: Icono, vistaMapa }) => {
              const activo = vistaMapa
                ? ubicacion.pathname === '/explorar' && enVistaMapa
                : to === '/explorar'
                  ? ubicacion.pathname === '/explorar' && !enVistaMapa
                  : ubicacion.pathname.startsWith(to);
              return (
                <li key={to}>
                  <Link
                    to={to}
                    aria-current={activo ? 'page' : undefined}
                    className={`flex min-h-16 flex-col items-center justify-center gap-0.5 text-xs font-extrabold transition-colors duration-200 ${
                      activo ? 'text-bosque-700' : 'text-suave'
                    }`}
                  >
                    <span
                      className={`grid h-8 w-14 place-items-center rounded-full transition-colors duration-200 ${
                        activo ? 'bg-hoja-200' : ''
                      }`}
                    >
                      <Icono className="size-5" aria-hidden="true" />
                    </span>
                    {etiqueta}
                  </Link>
                </li>
              );
            })}
          </ul>
        </nav>
      )}
    </div>
  );
}
