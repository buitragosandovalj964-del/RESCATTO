import { BellOff, CheckCheck, TriangleAlert } from 'lucide-react';
import { Link } from 'react-router-dom';
import { notificacionesApi } from '../api/notificacionesApi.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { useNotificaciones } from '../hooks/NotificacionesContext.jsx';
import Boton from '../componentes/ui/Boton.jsx';
import EstadoVacio from '../componentes/ui/EstadoVacio.jsx';
import { Esqueleto } from '../componentes/ui/Esqueleto.jsx';
import { useConsulta } from '../hooks/useConsulta.js';

const formateadorFecha = new Intl.DateTimeFormat('es-CO', { day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit', hour12: true });

/** Destino lógico de cada tipo de aviso según el rol de quien lo recibe. */
function destino(notificacion, rol) {
  if (rol === 'BUSINESS') return notificacion.type.startsWith('RESERVATION') ? '/negocio/reservas' : '/negocio';
  return notificacion.reservationId ? '/mis-reservas' : null;
}

export default function Notificaciones() {
  const { usuario } = useAuth();
  const { refrescar } = useNotificaciones();
  const { datos, cargando, error, reintentar } = useConsulta((signal) => notificacionesApi.listar({ tamano: 50 }, signal), []);
  const avisos = datos?.content ?? [];

  const marcarTodas = async () => {
    await notificacionesApi.marcarTodasLeidas();
    refrescar();
    reintentar();
  };

  const abrir = async (aviso) => {
    if (!aviso.read) {
      await notificacionesApi.marcarLeida(aviso.id).catch(() => {});
      refrescar();
    }
  };

  return (
    <div className="mx-auto max-w-2xl px-4 py-6 sm:px-6">
      <div className="flex items-center justify-between gap-3">
        <h1 className="text-3xl sm:text-4xl">Notificaciones</h1>
        {avisos.some((aviso) => !aviso.read) && (
          <Boton variante="suave" tamano="sm" icono={CheckCheck} onClick={marcarTodas}>Marcar todas</Boton>
        )}
      </div>

      <div className="mt-6" aria-live="polite">
        {cargando && avisos.length === 0 ? (
          <div className="space-y-3" aria-busy="true">{[1, 2, 3].map((n) => <Esqueleto key={n} className="h-24 w-full rounded-tarjeta" />)}</div>
        ) : error ? (
          <EstadoVacio icono={TriangleAlert} titulo="No pudimos cargar tus avisos" accion={<Boton onClick={reintentar}>Reintentar</Boton>} />
        ) : avisos.length === 0 ? (
          <EstadoVacio icono={BellOff} titulo="Todo en calma por aquí" texto="Cuando reserves, recojas o haya novedades de tu cuenta, te avisaremos en este lugar." />
        ) : (
          <ul className="space-y-3">
            {avisos.map((aviso) => {
              const enlace = destino(aviso, usuario.role);
              const contenido = (
                <>
                  <span aria-hidden="true" className={`mt-2 size-2.5 shrink-0 rounded-full ${aviso.read ? 'bg-arena-200' : 'bg-naranja-600'}`} />
                  <span className="min-w-0 flex-1">
                    <span className="flex items-baseline justify-between gap-3">
                      <span className={`font-display text-lg ${aviso.read ? '' : 'font-bold'}`}>{aviso.title}</span>
                      <time className="shrink-0 text-xs text-suave" dateTime={aviso.createdAt}>{formateadorFecha.format(new Date(aviso.createdAt))}</time>
                    </span>
                    <span className="mt-0.5 block text-sm text-suave">{aviso.message}</span>
                    {!aviso.read && <span className="sr-only">No leída</span>}
                  </span>
                </>
              );
              const clases = `flex gap-3 rounded-tarjeta p-4 shadow-suave transition-colors ${aviso.read ? 'bg-white' : 'bg-hoja-50'}`;
              return (
                <li key={aviso.id} className="animar-aparecer">
                  {enlace
                    ? <Link to={enlace} onClick={() => abrir(aviso)} className={`${clases} hover:bg-hoja-100`}>{contenido}</Link>
                    : <button type="button" onClick={() => abrir(aviso)} className={`${clases} w-full text-left`}>{contenido}</button>}
                </li>
              );
            })}
          </ul>
        )}
      </div>
    </div>
  );
}
