import { Clock, MapPin, Navigation, Ticket, TriangleAlert, XCircle } from 'lucide-react';
import { useState } from 'react';
import { reservasApi } from '../api/reservasApi.js';
import Boton from '../componentes/ui/Boton.jsx';
import EstadoVacio from '../componentes/ui/EstadoVacio.jsx';
import { Esqueleto } from '../componentes/ui/Esqueleto.jsx';
import Insignia from '../componentes/ui/Insignia.jsx';
import Modal from '../componentes/ui/Modal.jsx';
import { useToast } from '../componentes/ui/Toasts.jsx';
import { CodigoRecogida } from '../componentes/reservas/PanelReserva.jsx';
import { ImagenProducto } from '../componentes/explorar/TarjetaPublicacion.jsx';
import { mensajeDeError, useConsulta } from '../hooks/useConsulta.js';
import { useNotificaciones } from '../hooks/NotificacionesContext.jsx';
import { describirVentana, formatearPrecio, tiempoRestante } from '../utilidades/formato.js';

const ESTADOS = {
  CONFIRMED: { texto: 'Por recoger', variante: 'verde' },
  PENDING: { texto: 'Pendiente', variante: 'arena' },
  PICKED_UP: { texto: 'Recogida', variante: 'oscura' },
  CANCELLED: { texto: 'Cancelada', variante: 'arena' },
  EXPIRED: { texto: 'Vencida', variante: 'roja' },
};

export default function MisReservas() {
  const [historial, setHistorial] = useState(false);
  const [porCancelar, setPorCancelar] = useState(null);
  const [cancelando, setCancelando] = useState(false);
  const toast = useToast();
  const { refrescar } = useNotificaciones();
  const { datos, cargando, error, reintentar } = useConsulta(
    (signal) => reservasApi.listar({ historial }, signal),
    [historial],
  );
  const reservas = datos?.content ?? [];

  const cancelar = async () => {
    setCancelando(true);
    try {
      await reservasApi.cancelar(porCancelar.id);
      toast.exito('Reserva cancelada. Las unidades quedaron disponibles para otras personas.');
      setPorCancelar(null);
      reintentar();
      refrescar();
    } catch (fallo) {
      toast.error(mensajeDeError(fallo));
      setPorCancelar(null);
      reintentar();
    } finally {
      setCancelando(false);
    }
  };

  return (
    <div className="mx-auto max-w-3xl px-4 py-6 sm:px-6">
      <h1 className="text-3xl sm:text-4xl">Mis reservas</h1>

      <div role="tablist" aria-label="Tipo de reservas" className="mt-5 inline-flex rounded-full bg-arena-100 p-1">
        {[[false, 'Por recoger'], [true, 'Historial']].map(([valor, etiqueta]) => (
          <button key={String(valor)} type="button" role="tab" aria-selected={historial === valor}
            onClick={() => setHistorial(valor)}
            className={`min-h-11 rounded-full px-6 text-sm font-extrabold transition-colors duration-200 ${historial === valor ? 'bg-bosque-700 text-white shadow-suave' : 'text-suave'}`}>
            {etiqueta}
          </button>
        ))}
      </div>

      <div className="mt-6" aria-live="polite">
        {cargando && reservas.length === 0 ? (
          <div className="space-y-4" aria-busy="true"><Esqueleto className="h-64 w-full rounded-tarjeta" /><Esqueleto className="h-64 w-full rounded-tarjeta" /></div>
        ) : error ? (
          <EstadoVacio icono={TriangleAlert} titulo="No pudimos cargar tus reservas" texto="Revisa tu conexión e inténtalo de nuevo."
            accion={<Boton onClick={reintentar}>Reintentar</Boton>} />
        ) : reservas.length === 0 ? (
          <EstadoVacio icono={Ticket}
            titulo={historial ? 'Aún no tienes historial' : 'No tienes reservas por recoger'}
            texto={historial ? 'Aquí verás lo que recogiste, cancelaste o se venció.' : 'Encuentra algo rico cerca de ti y resérvalo en segundos.'}
            accion={!historial && <Boton to="/explorar">Explorar productos</Boton>} />
        ) : (
          <ul className="space-y-5">
            {reservas.map((reserva) => (
              <li key={reserva.id} className="animar-aparecer">
                <TarjetaReserva reserva={reserva} alCancelar={() => setPorCancelar(reserva)} />
              </li>
            ))}
          </ul>
        )}
      </div>

      <Modal abierto={Boolean(porCancelar)} alCerrar={() => !cancelando && setPorCancelar(null)} titulo="¿Cancelar esta reserva?">
        {porCancelar && (
          <div className="space-y-4">
            <p>
              Vas a cancelar <strong>{porCancelar.quantity} × {porCancelar.listing.name}</strong>. Las unidades quedarán
              disponibles para otras personas. Cancelar a tiempo no cuenta como inasistencia.
            </p>
            <div className="flex gap-3">
              <Boton variante="borde" className="flex-1" onClick={() => setPorCancelar(null)} disabled={cancelando}>Mantener</Boton>
              <Boton variante="peligro" className="flex-1" icono={XCircle} cargando={cancelando} onClick={cancelar}>Cancelar reserva</Boton>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}

function TarjetaReserva({ reserva, alCancelar }) {
  const { status, quantity, totalPrice, pickupCode, listing, cancellableUntil, cancelReason } = reserva;
  const estado = ESTADOS[status];
  const activa = status === 'CONFIRMED';
  const puedeCancelar = activa && cancellableUntil && new Date(cancellableUntil) > new Date();
  const { business } = listing;
  const enlaceMapa = `https://www.openstreetmap.org/?mlat=${business.latitude}&mlon=${business.longitude}#map=17/${business.latitude}/${business.longitude}`;

  return (
    <article className="overflow-hidden rounded-tarjeta bg-white shadow-suave">
      <div className="flex gap-4 p-4">
        <ImagenProducto src={listing.imageUrl} alt="" className="size-20 shrink-0 rounded-xl sm:size-24" />
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-2">
            <Insignia variante={estado.variante}>{estado.texto}</Insignia>
            {activa && <span className="flex items-center gap-1 text-xs font-bold text-suave"><Clock className="size-3.5" aria-hidden="true" />{tiempoRestante(listing.pickupDeadline)}</span>}
          </div>
          <h2 className="mt-1.5 line-clamp-2 font-display text-xl">{quantity} × {listing.name}</h2>
          <p className="text-sm text-suave">{business.name}</p>
        </div>
        <p className="shrink-0 font-display text-xl font-bold text-bosque-800">{Number(totalPrice) === 0 ? 'Gratis' : formatearPrecio(totalPrice)}</p>
      </div>

      {activa && (
        <div className="space-y-4 border-t border-arena-200 bg-hoja-50/60 p-4">
          <CodigoRecogida codigo={pickupCode} />
          <dl className="space-y-2 text-sm">
            <div className="flex gap-2"><Clock className="mt-0.5 size-4 shrink-0 text-bosque-600" aria-hidden="true" /><div><dt className="sr-only">Horario</dt><dd className="font-bold">{describirVentana(listing.pickupStart, listing.pickupDeadline)}</dd></div></div>
            <div className="flex gap-2"><MapPin className="mt-0.5 size-4 shrink-0 text-bosque-600" aria-hidden="true" /><div><dt className="sr-only">Dirección</dt><dd>{business.address}{business.neighborhood && `, ${business.neighborhood}`} · {business.city}</dd></div></div>
          </dl>
          <div className="flex flex-wrap gap-3">
            <a href={enlaceMapa} target="_blank" rel="noopener noreferrer"
              className="inline-flex min-h-11 items-center gap-2 rounded-control border-2 border-bosque-700 px-4 text-sm font-extrabold text-bosque-700 transition-colors hover:bg-hoja-50">
              <Navigation className="size-4" aria-hidden="true" /> Cómo llegar
            </a>
            {puedeCancelar ? (
              <Boton variante="fantasma" tamano="sm" onClick={alCancelar} className="text-peligro hover:bg-peligro-suave">Cancelar reserva</Boton>
            ) : (
              <p className="flex min-h-11 items-center text-xs text-suave">Ya no se puede cancelar: la recogida empieza pronto.</p>
            )}
          </div>
        </div>
      )}

      {!activa && (
        <p className="border-t border-arena-200 px-4 py-3 text-sm text-suave">
          {status === 'PICKED_UP' && 'Recogida. ¡Gracias por rescatar comida!'}
          {status === 'CANCELLED' && (cancelReason ?? 'Reserva cancelada.')}
          {status === 'EXPIRED' && 'No se recogió a tiempo y se registró una inasistencia.'}
        </p>
      )}
    </article>
  );
}
