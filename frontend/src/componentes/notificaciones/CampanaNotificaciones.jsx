import { Bell } from 'lucide-react';
import { Link } from 'react-router-dom';
import { useAuth } from '../../auth/AuthContext.jsx';
import { useNotificaciones } from '../../hooks/NotificacionesContext.jsx';

/** Campana del encabezado: enlaza al centro de notificaciones y muestra cuántas hay sin leer. */
export default function CampanaNotificaciones() {
  const { noLeidas } = useNotificaciones();
  const { usuario } = useAuth();
  const destino = usuario?.role === 'BUSINESS' ? '/negocio/notificaciones' : '/notificaciones';
  return (
    <Link
      to={destino}
      aria-label={noLeidas > 0 ? `Notificaciones, ${noLeidas} sin leer` : 'Notificaciones'}
      className="relative grid size-11 place-items-center rounded-full text-suave transition-colors hover:bg-arena-100"
    >
      <Bell className="size-5" aria-hidden="true" />
      {noLeidas > 0 && (
        <span className="absolute right-1 top-1 grid min-w-5 place-items-center rounded-full bg-naranja-600 px-1 text-[0.7rem] font-extrabold leading-5 text-white">
          {noLeidas > 9 ? '9+' : noLeidas}
        </span>
      )}
    </Link>
  );
}
