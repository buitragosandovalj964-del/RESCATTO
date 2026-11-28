import { CheckCircle2, Phone, Ticket, TriangleAlert } from 'lucide-react';
import { useState } from 'react';
import { negocioApi } from '../../api/negocioApi.js';
import Boton from '../../componentes/ui/Boton.jsx';
import Campo from '../../componentes/ui/Campo.jsx';
import EstadoVacio from '../../componentes/ui/EstadoVacio.jsx';
import { Esqueleto } from '../../componentes/ui/Esqueleto.jsx';
import Insignia from '../../componentes/ui/Insignia.jsx';
import Modal from '../../componentes/ui/Modal.jsx';
import { useToast } from '../../componentes/ui/Toasts.jsx';
import { mensajeDeError, useConsulta } from '../../hooks/useConsulta.js';
import { describirVentana, formatearHora, formatearPrecio } from '../../utilidades/formato.js';

const ESTADOS = {
  CONFIRMED: { texto: 'Por entregar', variante: 'verde' },
  PICKED_UP: { texto: 'Entregada', variante: 'oscura' },
  CANCELLED: { texto: 'Cancelada', variante: 'arena' },
  EXPIRED: { texto: 'No recogida', variante: 'roja' },
  PENDING: { texto: 'Pendiente', variante: 'arena' },
};

/** Reservas de las publicaciones del negocio. El negocio NO ve el código: el cliente se lo muestra y se digita. */
export default function ReservasNegocio() {
  const toast = useToast();
  const [historial, setHistorial] = useState(false);
  const [aValidar, setAValidar] = useState(null);
  const [codigo, setCodigo] = useState('');
  const [error, setError] = useState('');
  const [validando, setValidando] = useState(false);
  const { datos, cargando, error: errorCarga, reintentar } = useConsulta((signal) => negocioApi.listarReservas({ historial }, signal), [historial]);
  const reservas = datos?.content ?? [];

  const abrir = (reserva) => { setAValidar(reserva); setCodigo(''); setError(''); };

  const validar = async (evento) => {
    evento.preventDefault();
    setValidando(true);
    setError('');
    try {
      await negocioApi.validarCodigo(aValidar.id, codigo);
      toast.exito('¡Entrega confirmada!');
      setAValidar(null);
      reintentar();
    } catch (fallo) {
      setError(mensajeDeError(fallo));
      if (fallo?.response?.status === 409) reintentar();
      else setAValidar((actual) => actual && { ...actual, codeAttemptsRemaining: Math.max(0, actual.codeAttemptsRemaining - 1) });
    } finally {
      setValidando(false);
    }
  };

  return (
    <div className="mx-auto max-w-3xl">
      <h1 className="text-3xl sm:text-4xl">Reservas</h1>
      <p className="mt-1 text-suave">Pídele al cliente su código de 6 caracteres y confírmalo al entregar.</p>

      <div role="tablist" aria-label="Tipo de reservas" className="mt-5 inline-flex rounded-full bg-arena-100 p-1">
        {[[false, 'Por entregar'], [true, 'Historial']].map(([valor, etiqueta]) => (
          <button key={String(valor)} type="button" role="tab" aria-selected={historial === valor} onClick={() => setHistorial(valor)}
            className={`min-h-11 rounded-full px-6 text-sm font-extrabold transition-colors duration-200 ${historial === valor ? 'bg-bosque-700 text-white shadow-suave' : 'text-suave'}`}>{etiqueta}</button>
        ))}
      </div>

      <div className="mt-6" aria-live="polite">
        {cargando && reservas.length === 0 ? (
          <div className="space-y-3" aria-busy="true">{[1, 2].map((n) => <Esqueleto key={n} className="h-36 w-full rounded-tarjeta" />)}</div>
        ) : errorCarga ? (
          <EstadoVacio icono={TriangleAlert} titulo="No pudimos cargar las reservas" accion={<Boton onClick={reintentar}>Reintentar</Boton>} />
        ) : reservas.length === 0 ? (
          <EstadoVacio icono={Ticket} titulo={historial ? 'Aún no hay historial' : 'No hay reservas por entregar'}
            texto={historial ? 'Aquí quedará el registro de entregas, cancelaciones y reservas no recogidas.' : 'Cuando alguien reserve una de tus publicaciones, aparecerá aquí.'} />
        ) : (
          <ul className="space-y-4">
            {reservas.map((reserva) => {
              const etiqueta = ESTADOS[reserva.status];
              const activa = reserva.status === 'CONFIRMED';
              return (
                <li key={reserva.id} className="animar-aparecer rounded-tarjeta bg-white p-4 shadow-suave">
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div className="min-w-0">
                      <Insignia variante={etiqueta.variante}>{etiqueta.texto}</Insignia>
                      <h2 className="mt-1 font-display text-xl">{reserva.quantity} × {reserva.listing.name}</h2>
                      <p className="text-sm text-suave">
                        {reserva.client.organization ? `${reserva.client.organizationName} (organización)` : reserva.client.name}
                        {reserva.client.phone && <span className="ml-2 inline-flex items-center gap-1"><Phone className="size-3.5" aria-hidden="true" />{reserva.client.phone}</span>}
                      </p>
                      <p className="text-sm text-suave">Recoge: {describirVentana(reserva.listing.pickupStart, reserva.listing.pickupDeadline)}</p>
                      {reserva.pickedUpAt && <p className="text-sm font-bold text-bosque-700">Entregada a las {formatearHora(reserva.pickedUpAt)}</p>}
                    </div>
                    <p className="font-display text-xl font-bold text-bosque-800">{Number(reserva.totalPrice) === 0 ? 'Gratis' : formatearPrecio(reserva.totalPrice)}</p>
                  </div>
                  {activa && (
                    <div className="mt-4">
                      {reserva.codeAttemptsRemaining === 0
                        ? <p role="status" className="rounded-control bg-peligro-suave p-3 text-sm font-bold text-peligro">Bloqueada por demasiados códigos incorrectos. Contacta a soporte.</p>
                        : <Boton icono={CheckCircle2} onClick={() => abrir(reserva)} className="w-full sm:w-auto">Validar código y entregar</Boton>}
                    </div>
                  )}
                </li>
              );
            })}
          </ul>
        )}
      </div>

      <Modal abierto={Boolean(aValidar)} alCerrar={() => !validando && setAValidar(null)} titulo="Validar código de recogida">
        {aValidar && (
          <form onSubmit={validar} className="space-y-4" noValidate>
            <p>Pídele al cliente el código de <strong>{aValidar.quantity} × {aValidar.listing.name}</strong>.</p>
            <Campo etiqueta="Código de 6 caracteres" value={codigo} onChange={(e) => setCodigo(e.target.value.toUpperCase())} error={error}
              maxLength={7} autoComplete="off" autoCapitalize="characters" spellCheck="false" inputMode="text"
              className="[&_input]:text-center [&_input]:font-mono [&_input]:text-2xl [&_input]:font-extrabold [&_input]:tracking-[0.3em]"
              ayuda={`Intentos restantes: ${aValidar.codeAttemptsRemaining}`} />
            <div className="flex gap-3">
              <Boton variante="borde" className="flex-1" onClick={() => setAValidar(null)} disabled={validando}>Cerrar</Boton>
              <Boton type="submit" className="flex-1" cargando={validando} disabled={codigo.replace(/[\s-]/g, '').length < 6}>Entregar</Boton>
            </div>
          </form>
        )}
      </Modal>
    </div>
  );
}
