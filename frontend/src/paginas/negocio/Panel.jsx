import { ArrowRight, Banknote, Leaf, Package, Percent, Store, Ticket, TriangleAlert, Wallet } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { negocioApi } from '../../api/negocioApi.js';
import BarraSegmentada from '../../componentes/graficos/BarraSegmentada.jsx';
import BarrasHorizontales from '../../componentes/graficos/BarrasHorizontales.jsx';
import GraficoBarrasDiarias from '../../componentes/graficos/GraficoBarrasDiarias.jsx';
import TarjetaIndicador from '../../componentes/graficos/TarjetaIndicador.jsx';
import Boton from '../../componentes/ui/Boton.jsx';
import EstadoVacio from '../../componentes/ui/EstadoVacio.jsx';
import { Esqueleto } from '../../componentes/ui/Esqueleto.jsx';
import { useConsulta } from '../../hooks/useConsulta.js';
import { formatearPrecio } from '../../utilidades/formato.js';
import { ESTADOS_NEGOCIO } from './MiNegocio.jsx';

const PERIODOS = [[7, '7 días'], [30, '30 días'], [90, '90 días']];
const formatoEntero = new Intl.NumberFormat('es-CO');
const formatoDecimal = new Intl.NumberFormat('es-CO', { minimumFractionDigits: 1, maximumFractionDigits: 1 });

function Seccion({ titulo, descripcion, children }) {
  return (
    <section className="rounded-tarjeta bg-white p-4 shadow-suave sm:p-5">
      <h2 className="text-xl">{titulo}</h2>
      {descripcion && <p className="mt-0.5 text-sm text-suave">{descripcion}</p>}
      <div className="mt-4">{children}</div>
    </section>
  );
}

/** Panel del negocio: todos los indicadores salen de los datos reales (consultas agregadas en el backend). */
export default function Panel() {
  const [dias, setDias] = useState(30);
  const { datos: negocio, cargando: cargandoNegocio } = useConsulta((signal) => negocioApi.obtenerMiNegocio(signal), []);
  const verificado = negocio?.verificationStatus === 'VERIFIED';
  const { datos: panel, cargando: cargandoPanel, error: errorPanel, reintentar } = useConsulta(
    (signal) => (negocio ? negocioApi.obtenerPanel(dias, signal) : Promise.resolve(null)),
    [dias, Boolean(negocio)],
  );

  if (cargandoNegocio) return <div className="mx-auto max-w-5xl space-y-4" aria-busy="true"><Esqueleto className="h-10 w-1/2" /><Esqueleto className="h-40 w-full rounded-tarjeta" /></div>;

  if (!negocio) {
    return (
      <EstadoVacio icono={Store} titulo="Registra tu negocio para empezar"
        texto="Cuéntanos dónde estás y qué tipo de establecimiento eres. Lo revisamos y podrás publicar tus excedentes."
        accion={<Boton to="/negocio/perfil" tamano="lg">Registrar mi negocio</Boton>} />
    );
  }

  const estado = ESTADOS_NEGOCIO[negocio.verificationStatus];
  const IconoEstado = estado.icono;
  const unidades = panel?.units;
  const finalizadas = unidades?.finished;

  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-3xl sm:text-4xl">{negocio.name}</h1>
          <p className="text-suave">Tu impacto, con datos reales de tus publicaciones.</p>
        </div>
        <div role="group" aria-label="Período" className="inline-flex rounded-full bg-arena-100 p-1">
          {PERIODOS.map(([valor, etiqueta]) => (
            <button key={valor} type="button" aria-pressed={dias === valor} onClick={() => setDias(valor)}
              className={`min-h-10 rounded-full px-4 text-sm font-extrabold transition-colors duration-200 ${dias === valor ? 'bg-bosque-700 text-white shadow-suave' : 'text-suave'}`}>
              {etiqueta}
            </button>
          ))}
        </div>
      </div>

      {!verificado && (
        <div role="status" className={`flex gap-3 rounded-tarjeta p-4 ${estado.clases}`}>
          <IconoEstado className="mt-0.5 size-5 shrink-0" aria-hidden="true" />
          <div>
            <p className="font-extrabold">{estado.texto}</p>
            <p className="text-sm">{estado.detalle}</p>
            {negocio.statusReason && <p className="mt-1 text-sm font-bold">Motivo: {negocio.statusReason}</p>}
          </div>
        </div>
      )}

      {errorPanel ? (
        <EstadoVacio icono={TriangleAlert} titulo="No pudimos cargar tu panel" accion={<Boton onClick={reintentar}>Reintentar</Boton>} />
      ) : cargandoPanel && !panel ? (
        <div className="space-y-4" aria-busy="true" aria-label="Cargando indicadores">
          <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">{Array.from({ length: 8 }, (_, n) => <Esqueleto key={n} className="h-28 rounded-tarjeta" />)}</div>
          <Esqueleto className="h-72 w-full rounded-tarjeta" />
        </div>
      ) : panel && (
        <>
          <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
            <TarjetaIndicador destacada icono={Banknote} etiqueta="Ingresos generados" valor={formatearPrecio(panel.money.revenue)}
              nota="Cobrado en reservas recogidas" className="col-span-2" />
            <TarjetaIndicador destacada icono={Percent} etiqueta="Aprovechamiento"
              valor={panel.utilizationPercent == null ? '—' : `${formatoDecimal.format(panel.utilizationPercent)} %`}
              nota={panel.utilizationPercent == null ? 'Aún no hay publicaciones finalizadas' : 'Recogidas ÷ publicadas (finalizadas)'} className="col-span-2" />
            <TarjetaIndicador icono={Package} etiqueta="Publicaciones activas" valor={formatoEntero.format(panel.listings.active)}
              nota={`${panel.listings.soldOut} agotadas · ${panel.listings.draft} borradores`} />
            <TarjetaIndicador icono={Ticket} etiqueta="Por entregar" valor={formatoEntero.format(unidades.pendingPickup)} nota="Unidades reservadas" />
            <TarjetaIndicador icono={Wallet} etiqueta="Valor rescatado" valor={formatearPrecio(panel.money.recoveredValue)} nota="A precio original" />
            <TarjetaIndicador icono={Leaf} etiqueta="Kg estimados" valor={`≈ ${formatoDecimal.format(unidades.estimatedKg)}`}
              nota="Estimación por unidad y categoría" />
          </div>

          <Seccion titulo="Unidades recogidas por día" descripcion={`Últimos ${panel.periodDays} días, según el día de recogida.`}>
            <GraficoBarrasDiarias dias={panel.daily} />
          </Seccion>

          <div className="grid gap-6 lg:grid-cols-2">
            <Seccion titulo="Qué pasó con tus unidades"
              descripcion="Solo de publicaciones ya finalizadas: lo publicado se reparte siempre entre estas tres partes.">
              <BarraSegmentada titulo="Resultado de las unidades de publicaciones finalizadas"
                valores={{ recogidas: finalizadas.pickedUp, sinVender: finalizadas.unsold, noRecogidas: finalizadas.noShow }} />
              {unidades.cancelledReservations > 0 && (
                <p className="mt-3 text-xs text-suave">Además hubo {unidades.cancelledReservations} reservas canceladas; sus unidades volvieron al inventario.</p>
              )}
            </Seccion>

            <Seccion titulo="Productos más recogidos" descripcion="Unidades entregadas en el período.">
              {panel.topProducts.length === 0
                ? <p className="rounded-control bg-arena-50 p-4 text-sm text-suave">Cuando entregues tus primeras reservas, aquí verás qué se rescata más.</p>
                : <BarrasHorizontales titulo="Productos más recogidos" items={panel.topProducts.map((p) => ({ nombre: p.name, valor: p.unitsPickedUp }))} />}
            </Seccion>
          </div>

          <Seccion titulo="Por categoría" descripcion="Unidades recogidas según el tipo de alimento.">
            {panel.byCategory.length === 0
              ? <p className="rounded-control bg-arena-50 p-4 text-sm text-suave">Sin entregas en este período.</p>
              : <BarrasHorizontales titulo="Unidades recogidas por categoría" items={panel.byCategory.map((c) => ({ nombre: c.category, valor: c.unitsPickedUp }))} />}
          </Seccion>

          <p className="text-xs text-suave">
            Definiciones: «recogidas» son reservas entregadas con el código; «no recogidas», reservas que vencieron; «sin vender», unidades que
            nadie reservó (o que se cancelaron) al terminar la publicación. Los kilos son una estimación, no una medición.
          </p>
        </>
      )}

      <div className="grid gap-4 sm:grid-cols-3">
        {[
          verificado && { a: '/negocio/publicaciones/nueva', t: 'Publicar un excedente' },
          { a: '/negocio/reservas', t: 'Validar reservas' },
          { a: '/negocio/perfil', t: 'Datos del negocio' },
        ].filter(Boolean).map(({ a, t }) => (
          <Link key={a} to={a} className="group flex min-h-14 items-center justify-between gap-3 rounded-tarjeta bg-white px-5 shadow-suave transition-all duration-200 hover:-translate-y-0.5 hover:shadow-elevada">
            <span className="font-display text-lg">{t}</span>
            <ArrowRight className="size-5 shrink-0 text-bosque-600 transition-transform group-hover:translate-x-1" aria-hidden="true" />
          </Link>
        ))}
      </div>
    </div>
  );
}
