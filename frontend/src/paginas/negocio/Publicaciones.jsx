import { Clock, Package, Pause, Pencil, Plus, Rocket, TriangleAlert, XCircle } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { negocioApi } from '../../api/negocioApi.js';
import { ImagenProducto } from '../../componentes/explorar/TarjetaPublicacion.jsx';
import Boton from '../../componentes/ui/Boton.jsx';
import Campo from '../../componentes/ui/Campo.jsx';
import EstadoVacio from '../../componentes/ui/EstadoVacio.jsx';
import { Esqueleto } from '../../componentes/ui/Esqueleto.jsx';
import Insignia from '../../componentes/ui/Insignia.jsx';
import Modal from '../../componentes/ui/Modal.jsx';
import { useToast } from '../../componentes/ui/Toasts.jsx';
import { mensajeDeError, useConsulta } from '../../hooks/useConsulta.js';
import { describirVentana, formatearPrecio } from '../../utilidades/formato.js';

export const ESTADOS_PUBLICACION = {
  DRAFT: { texto: 'Borrador', variante: 'arena' },
  ACTIVE: { texto: 'Activa', variante: 'verde' },
  SOLD_OUT: { texto: 'Agotada', variante: 'naranja' },
  COMPLETED: { texto: 'Completada', variante: 'oscura' },
  EXPIRED: { texto: 'Vencida', variante: 'roja' },
  CANCELLED: { texto: 'Cancelada', variante: 'roja' },
};

const FILTROS = [['', 'Todas'], ['ACTIVE', 'Activas'], ['DRAFT', 'Borradores'], ['SOLD_OUT', 'Agotadas'], ['COMPLETED', 'Completadas'], ['EXPIRED', 'Vencidas'], ['CANCELLED', 'Canceladas']];
const EDITABLES = ['DRAFT', 'ACTIVE', 'SOLD_OUT'];

export default function Publicaciones() {
  const toast = useToast();
  const [estado, setEstado] = useState('');
  const [porCancelar, setPorCancelar] = useState(null);
  const [motivo, setMotivo] = useState('');
  const [trabajando, setTrabajando] = useState(null);
  const { datos, cargando, error, reintentar } = useConsulta((signal) => negocioApi.listarPublicaciones({ estado }, signal), [estado]);
  const publicaciones = datos?.content ?? [];

  const ejecutar = async (id, accion, mensajeOk) => {
    setTrabajando(id);
    try {
      await accion();
      toast.exito(mensajeOk);
    } catch (fallo) {
      toast.error(mensajeDeError(fallo));
    } finally {
      setTrabajando(null);
      reintentar();
    }
  };

  const cancelar = async () => {
    const { id } = porCancelar;
    setPorCancelar(null);
    await ejecutar(id, () => negocioApi.cancelarPublicacion(id, motivo), 'Publicación cancelada. Avisamos a quienes la habían reservado.');
    setMotivo('');
  };

  return (
    <div className="mx-auto max-w-4xl">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="text-3xl sm:text-4xl">Publicaciones</h1>
        <Boton to="/negocio/publicaciones/nueva" icono={Plus}>Nueva publicación</Boton>
      </div>

      <div className="-mx-4 mt-5 flex gap-2 overflow-x-auto px-4 pb-1 sin-barra-scroll sm:mx-0 sm:px-0" role="group" aria-label="Filtrar por estado">
        {FILTROS.map(([valor, etiqueta]) => (
          <button key={valor} type="button" onClick={() => setEstado(valor)} aria-pressed={estado === valor}
            className={`min-h-10 shrink-0 rounded-full border-2 px-4 text-sm font-extrabold transition-colors duration-200 ${estado === valor ? 'border-bosque-700 bg-bosque-700 text-white' : 'border-arena-200 bg-white hover:border-bosque-500'}`}>
            {etiqueta}
          </button>
        ))}
      </div>

      <div className="mt-6" aria-live="polite">
        {cargando && publicaciones.length === 0 ? (
          <div className="space-y-3" aria-busy="true">{[1, 2, 3].map((n) => <Esqueleto key={n} className="h-32 w-full rounded-tarjeta" />)}</div>
        ) : error ? (
          <EstadoVacio icono={TriangleAlert} titulo="No pudimos cargar tus publicaciones" accion={<Boton onClick={reintentar}>Reintentar</Boton>} />
        ) : publicaciones.length === 0 ? (
          <EstadoVacio icono={Package} titulo={estado ? 'No hay publicaciones con este estado' : 'Aún no has publicado nada'}
            texto="Publica los excedentes del día y deja que alguien cerca los rescate."
            accion={<Boton to="/negocio/publicaciones/nueva" icono={Plus}>Crear la primera</Boton>} />
        ) : (
          <ul className="space-y-4">
            {publicaciones.map((p) => {
              const etiqueta = ESTADOS_PUBLICACION[p.status];
              const ocupado = trabajando === p.id;
              return (
                <li key={p.id} className="animar-aparecer overflow-hidden rounded-tarjeta bg-white shadow-suave">
                  <div className="flex gap-4 p-4">
                    <ImagenProducto src={p.imageUrl} alt="" className="size-20 shrink-0 rounded-xl sm:size-24" />
                    <div className="min-w-0 flex-1">
                      <Insignia variante={etiqueta.variante}>{etiqueta.texto}</Insignia>
                      <h2 className="mt-1 truncate font-display text-xl">{p.name}</h2>
                      <p className="flex items-center gap-1.5 text-sm text-suave"><Clock className="size-4 shrink-0" aria-hidden="true" />{describirVentana(p.pickupStart, p.pickupDeadline)}</p>
                      <p className="mt-1 text-sm">
                        <strong>{p.free ? 'Gratis' : formatearPrecio(p.rescuePrice)}</strong> · {p.availableQuantity} de {p.totalQuantity} disponibles
                        {p.reservedQuantity > 0 && <span className="text-suave"> · {p.reservedQuantity} reservadas</span>}
                      </p>
                      {p.cancelReason && <p className="mt-1 text-xs text-suave">Motivo: {p.cancelReason}</p>}
                    </div>
                  </div>
                  <div className="flex flex-wrap gap-2 border-t border-arena-200 bg-arena-50 px-4 py-3">
                    {EDITABLES.includes(p.status) && (
                      <Boton to={`/negocio/publicaciones/${p.id}/editar`} variante="suave" tamano="sm" icono={Pencil}>Editar</Boton>
                    )}
                    {p.status === 'DRAFT' && (
                      <Boton tamano="sm" icono={Rocket} cargando={ocupado} onClick={() => ejecutar(p.id, () => negocioApi.publicar(p.id), 'Publicación activa. ¡Ya la pueden reservar!')}>Publicar</Boton>
                    )}
                    {p.status === 'ACTIVE' && p.reservedQuantity === 0 && (
                      <Boton variante="borde" tamano="sm" icono={Pause} cargando={ocupado} onClick={() => ejecutar(p.id, () => negocioApi.pausar(p.id), 'Publicación pausada (borrador).')}>Pausar</Boton>
                    )}
                    {['DRAFT', 'ACTIVE', 'SOLD_OUT'].includes(p.status) && (
                      <Boton variante="fantasma" tamano="sm" icono={XCircle} className="text-peligro hover:bg-peligro-suave" onClick={() => setPorCancelar(p)}>Cancelar</Boton>
                    )}
                    <Link to="/negocio/reservas" className="ml-auto inline-flex min-h-10 items-center text-sm font-extrabold text-bosque-700 underline underline-offset-4">Ver reservas</Link>
                  </div>
                </li>
              );
            })}
          </ul>
        )}
      </div>

      <Modal abierto={Boolean(porCancelar)} alCerrar={() => setPorCancelar(null)} titulo="¿Cancelar esta publicación?">
        {porCancelar && (
          <div className="space-y-4">
            <p>
              «{porCancelar.name}» dejará de estar disponible.
              {porCancelar.reservedQuantity > 0 && <strong> Se cancelarán las {porCancelar.reservedQuantity} unidades reservadas y avisaremos a cada cliente.</strong>}
            </p>
            <Campo etiqueta="Motivo (opcional)" value={motivo} onChange={(e) => setMotivo(e.target.value)} maxLength={300} />
            <div className="flex gap-3">
              <Boton variante="borde" className="flex-1" onClick={() => setPorCancelar(null)}>Mantener</Boton>
              <Boton variante="peligro" className="flex-1" onClick={cancelar}>Cancelar publicación</Boton>
            </div>
          </div>
        )}
      </Modal>
    </div>
  );
}
