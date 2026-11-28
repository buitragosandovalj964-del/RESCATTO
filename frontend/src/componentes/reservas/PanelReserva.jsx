import { Check, Copy, Minus, Plus, ShieldCheck, Wallet } from 'lucide-react';
import { useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { MAXIMO_POR_RESERVA, reservasApi } from '../../api/reservasApi.js';
import { useAuth } from '../../auth/AuthContext.jsx';
import { mensajeDeError } from '../../hooks/useConsulta.js';
import { useNotificaciones } from '../../hooks/NotificacionesContext.jsx';
import { describirVentana, formatearPrecio, tiempoRestante } from '../../utilidades/formato.js';
import Boton from '../ui/Boton.jsx';
import Modal from '../ui/Modal.jsx';
import { useToast } from '../ui/Toasts.jsx';

/** Código de recogida en grande, fácil de leer y de mostrar en el mostrador. */
export function CodigoRecogida({ codigo, className = '' }) {
  const toast = useToast();
  const copiar = async () => {
    try {
      await navigator.clipboard.writeText(codigo);
      toast.exito('Código copiado');
    } catch {
      toast.info('Cópialo manualmente: ' + codigo);
    }
  };
  return (
    <div className={`rounded-tarjeta bg-bosque-900 p-5 text-center text-crema ${className}`}>
      <p className="text-sm font-bold text-hoja-200">Tu código de recogida</p>
      <p className="my-2 font-mono text-5xl font-extrabold tracking-[0.18em]" aria-label={`Código ${codigo.split('').join(' ')}`}>
        {codigo}
      </p>
      <button type="button" onClick={copiar}
        className="mx-auto inline-flex min-h-11 items-center gap-2 rounded-full px-4 text-sm font-extrabold text-hoja-200 transition-colors hover:bg-bosque-800">
        <Copy className="size-4" aria-hidden="true" /> Copiar
      </button>
    </div>
  );
}

/**
 * Selector de cantidad + confirmación + resultado. El precio y el total que se muestran son una
 * VISTA PREVIA: el backend vuelve a calcular todo y nunca recibe un precio del cliente.
 */
export default function PanelReserva({ producto }) {
  const { usuario } = useAuth();
  const toast = useToast();
  const { refrescar } = useNotificaciones();
  const ubicacion = useLocation();
  const [cantidad, setCantidad] = useState(1);
  const [abierto, setAbierto] = useState(false);
  const [enviando, setEnviando] = useState(false);
  const [error, setError] = useState('');
  const [reserva, setReserva] = useState(null);

  const { id, name, free, rescuePrice, availableQuantity, pickupStart, pickupDeadline, business } = producto;
  const maximo = Math.min(availableQuantity, MAXIMO_POR_RESERVA);
  const total = free ? 0 : Number(rescuePrice) * cantidad;
  const esOrganizacionConPago = usuario?.clientType === 'ORGANIZATION' && !free;
  const restringidoHasta = usuario?.restrictedUntil && new Date(usuario.restrictedUntil) > new Date() ? usuario.restrictedUntil : null;

  const abrir = () => { setError(''); setReserva(null); setAbierto(true); };
  const cerrar = () => { if (!enviando) setAbierto(false); };

  const confirmar = async () => {
    setEnviando(true);
    setError('');
    try {
      setReserva(await reservasApi.crear(id, cantidad));
      refrescar(); // el aviso de "reserva confirmada" aparece en la campana al instante
    } catch (fallo) {
      setError(mensajeDeError(fallo));
      if (fallo?.response?.status === 409) toast.info('Revisa la disponibilidad e inténtalo de nuevo.');
    } finally {
      setEnviando(false);
    }
  };

  let accion;
  if (!usuario) {
    accion = (
      <Boton to="/ingresar" state={{ desde: ubicacion.pathname }} tamano="lg" className="w-full">
        Ingresa para reservar
      </Boton>
    );
  } else if (usuario.role !== 'CLIENT') {
    accion = <p className="rounded-control bg-arena-100 p-3 text-center text-sm font-bold text-suave">Solo las cuentas de cliente pueden reservar.</p>;
  } else if (restringidoHasta) {
    accion = <p role="status" className="rounded-control bg-naranja-50 p-3 text-center text-sm font-bold text-naranja-700">
      Tus reservas están pausadas hasta el {new Date(restringidoHasta).toLocaleDateString('es-CO', { day: 'numeric', month: 'long' })} por inasistencias.
    </p>;
  } else if (esOrganizacionConPago) {
    accion = <p role="status" className="rounded-control bg-arena-100 p-3 text-center text-sm font-bold text-suave">Las organizaciones solo pueden reservar productos gratuitos.</p>;
  } else {
    accion = <Boton onClick={abrir} tamano="lg" className="w-full">Reservar {free ? 'gratis' : formatearPrecio(total)}</Boton>;
  }

  const puedeReservar = usuario?.role === 'CLIENT' && !restringidoHasta && !esOrganizacionConPago;

  const selector = (
          <div className="flex items-center justify-between gap-4">
            <div>
              <p className="text-sm font-bold text-suave">Cantidad</p>
              <p className="text-xs text-suave">Máximo {maximo} por reserva</p>
            </div>
            <div className="flex items-center gap-1 rounded-full bg-hoja-50 p-1" role="group" aria-label="Cantidad a reservar">
              <button type="button" onClick={() => setCantidad((v) => Math.max(1, v - 1))} disabled={cantidad <= 1}
                aria-label="Quitar una unidad" className="grid size-11 place-items-center rounded-full text-bosque-800 transition-colors hover:bg-hoja-200 disabled:opacity-40">
                <Minus className="size-5" aria-hidden="true" />
              </button>
              <output aria-live="polite" className="w-10 text-center font-display text-2xl font-bold">{cantidad}</output>
              <button type="button" onClick={() => setCantidad((v) => Math.min(maximo, v + 1))} disabled={cantidad >= maximo}
                aria-label="Agregar una unidad" className="grid size-11 place-items-center rounded-full text-bosque-800 transition-colors hover:bg-hoja-200 disabled:opacity-40">
                <Plus className="size-5" aria-hidden="true" />
              </button>
            </div>
          </div>

  );

  return (
    <>
      <section className={`space-y-4 rounded-tarjeta border-2 border-hoja-200 bg-white p-5 ${puedeReservar ? 'hidden lg:block' : ''}`} aria-label="Reservar">
        {puedeReservar && selector}
        {accion}
        <p className="flex items-center gap-2 text-xs text-suave">
          <Wallet className="size-4 shrink-0" aria-hidden="true" /> Pagas directamente en el negocio al recoger. Sin pagos en línea.
        </p>
      </section>

      {/* Barra fija en móvil: el precio y el CTA siempre a mano. */}
      <div className="fixed inset-x-0 bottom-16 z-30 border-t border-arena-200 bg-crema/95 p-3 backdrop-blur lg:hidden">
        <div className="mx-auto flex max-w-lg items-center justify-between gap-3 px-2">
          <div>
            <p className="font-display text-2xl font-bold leading-none text-bosque-800">{free ? 'Gratis' : formatearPrecio(rescuePrice)}</p>
            <p className="mt-1 text-xs font-bold text-suave">{tiempoRestante(pickupDeadline)}</p>
          </div>
          {puedeReservar
            ? <Boton onClick={abrir} className="min-w-40">Reservar</Boton>
            : !usuario && <Boton to="/ingresar" state={{ desde: ubicacion.pathname }} className="min-w-40">Ingresar</Boton>}
        </div>
      </div>

      <Modal abierto={abierto} alCerrar={cerrar} titulo={reserva ? '¡Reserva confirmada!' : 'Confirma tu reserva'}>
        {reserva ? (
          <div className="space-y-4">
            <CodigoRecogida codigo={reserva.pickupCode} />
            <p className="text-center text-sm text-suave">
              Muestra este código en <strong className="text-tinta">{business.name}</strong> al recoger. También lo encuentras en «Mis reservas».
            </p>
            <div className="flex gap-3">
              <Boton variante="borde" className="flex-1" onClick={() => setAbierto(false)}>Cerrar</Boton>
              <Boton to="/mis-reservas" className="flex-1">Ver mis reservas</Boton>
            </div>
          </div>
        ) : (
          <div className="space-y-4">
            <div className="rounded-tarjeta bg-hoja-50 p-4">{selector}</div>
            <dl className="space-y-3 rounded-tarjeta bg-white p-4">
              <div className="flex justify-between gap-4"><dt className="text-suave">Producto</dt><dd className="text-right font-extrabold">{name}</dd></div>
              <div className="flex justify-between gap-4"><dt className="text-suave">Cantidad</dt><dd className="font-extrabold">{cantidad}</dd></div>
              <div className="flex justify-between gap-4"><dt className="text-suave">Recoges</dt><dd className="text-right font-extrabold">{describirVentana(pickupStart, pickupDeadline)}</dd></div>
              <div className="flex justify-between gap-4"><dt className="text-suave">En</dt><dd className="text-right font-extrabold">{business.name}</dd></div>
              <div className="flex justify-between gap-4 border-t border-arena-200 pt-3 text-lg">
                <dt className="font-extrabold">Total a pagar al recoger</dt>
                <dd className="font-display text-2xl font-bold text-bosque-800">{free ? 'Gratis' : formatearPrecio(total)}</dd>
              </div>
            </dl>
            <p className="flex gap-2 text-xs text-suave">
              <ShieldCheck className="size-4 shrink-0 text-bosque-700" aria-hidden="true" />
              El negocio es responsable del alimento. Puedes cancelar hasta 60 minutos antes de que empiece la recogida; si no recoges, se registra una inasistencia.{' '}
              <Link to="/terminos" target="_blank" className="font-extrabold text-bosque-700 underline underline-offset-4">Ver términos</Link>
            </p>
            {error && <p role="alert" className="rounded-control bg-peligro-suave px-4 py-3 text-sm font-bold text-peligro">{error}</p>}
            <div className="flex gap-3">
              <Boton variante="borde" className="flex-1" onClick={cerrar} disabled={enviando}>Volver</Boton>
              <Boton className="flex-1" icono={Check} cargando={enviando} onClick={confirmar}>Confirmar</Boton>
            </div>
          </div>
        )}
      </Modal>
    </>
  );
}
