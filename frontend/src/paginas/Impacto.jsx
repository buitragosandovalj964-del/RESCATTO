import { Building2, HandHeart, Info, Leaf, Package, ShoppingBasket, TriangleAlert } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { publicacionesApi } from '../api/publicacionesApi.js';
import BarrasHorizontales from '../componentes/graficos/BarrasHorizontales.jsx';
import Boton from '../componentes/ui/Boton.jsx';
import EstadoVacio from '../componentes/ui/EstadoVacio.jsx';
import { Esqueleto } from '../componentes/ui/Esqueleto.jsx';
import Insignia from '../componentes/ui/Insignia.jsx';
import { useConsulta } from '../hooks/useConsulta.js';

const entero = new Intl.NumberFormat('es-CO');
const decimal = new Intl.NumberFormat('es-CO', { minimumFractionDigits: 1, maximumFractionDigits: 1 });

function Cifra({ icono: Icono, valor, etiqueta, nota, estimado = false }) {
  return (
    <div className="rounded-tarjeta bg-white p-5 shadow-suave">
      <p className="flex items-center gap-2 text-sm font-bold text-suave"><Icono className="size-4" aria-hidden="true" />{etiqueta}</p>
      <p className="mt-1 flex flex-wrap items-baseline gap-x-2 font-display text-4xl font-bold tabular-nums text-bosque-900">
        {valor}
        {estimado && <Insignia variante="naranja" className="align-middle">estimado</Insignia>}
      </p>
      {nota && <p className="mt-1 text-xs text-suave">{nota}</p>}
    </div>
  );
}

/** Página pública de impacto: solo agregados reales de la base de datos. Los kilos van SIEMPRE como estimación. */
export default function Impacto() {
  const [dias, setDias] = useState(null);
  const { datos, cargando, error, reintentar } = useConsulta((signal) => publicacionesApi.impacto(dias, signal), [dias]);
  const totales = datos?.totals;
  const sinDatos = totales && totales.unitsRecovered === 0;

  return (
    <div className="mx-auto max-w-5xl px-4 py-8 sm:px-6">
      <header className="max-w-2xl">
        <h1 className="text-4xl sm:text-5xl">Lo que la comunidad ha rescatado</h1>
        <p className="mt-3 text-lg text-suave">
          Cada cifra de esta página sale de reservas realmente recogidas en RESCATTO. No hay números inventados ni equivalencias ambientales sin sustento.
        </p>
      </header>

      <p role="note" className="mt-5 flex gap-3 rounded-tarjeta bg-arena-100 p-4 text-sm text-suave">
        <Info className="mt-0.5 size-5 shrink-0 text-bosque-700" aria-hidden="true" />
        <span><strong className="text-tinta">Esta es una demostración.</strong> Los negocios y las reservas son ficticios, creados para mostrar cómo se vería el impacto real de la plataforma.</span>
      </p>

      <div role="group" aria-label="Período" className="mt-6 inline-flex rounded-full bg-arena-100 p-1">
        {[[null, 'Todo el tiempo'], [30, 'Últimos 30 días']].map(([valor, etiqueta]) => (
          <button key={String(valor)} type="button" aria-pressed={dias === valor} onClick={() => setDias(valor)}
            className={`min-h-11 rounded-full px-5 text-sm font-extrabold transition-colors duration-200 ${dias === valor ? 'bg-bosque-700 text-white shadow-suave' : 'text-suave'}`}>
            {etiqueta}
          </button>
        ))}
      </div>

      <div className="mt-6" aria-live="polite">
        {cargando && !datos ? (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3" aria-busy="true">{Array.from({ length: 5 }, (_, n) => <Esqueleto key={n} className="h-32 rounded-tarjeta" />)}</div>
        ) : error ? (
          <EstadoVacio icono={TriangleAlert} titulo="No pudimos cargar el impacto" accion={<Boton onClick={reintentar}>Reintentar</Boton>} />
        ) : sinDatos ? (
          <EstadoVacio icono={Leaf} titulo="Todavía no hay entregas en este período" texto="Cuando se recojan las primeras reservas, el impacto aparecerá aquí." accion={<Boton to="/explorar">Explorar productos</Boton>} />
        ) : (
          <>
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              <Cifra icono={ShoppingBasket} valor={entero.format(totales.unitsRecovered)} etiqueta="Productos recuperados" nota="Unidades entregadas (porciones, piezas o bolsas)" />
              <Cifra icono={Leaf} valor={`≈ ${decimal.format(totales.estimatedKg)} kg`} estimado etiqueta="Alimento recuperado" nota="Unidades × un factor por categoría" />
              <Cifra icono={Package} valor={entero.format(totales.completedReservations)} etiqueta="Reservas completadas" nota={`${entero.format(totales.listingsWithRescue)} publicaciones con rescate`} />
              <Cifra icono={Building2} valor={entero.format(totales.participatingBusinesses)} etiqueta="Negocios participantes" nota={`${entero.format(totales.verifiedBusinesses)} negocios verificados en total`} />
              <Cifra icono={HandHeart} valor={entero.format(totales.participatingOrganizations)} etiqueta="Organizaciones participantes" nota="Con al menos una donación recogida" />
            </div>

            <p className="mt-4 text-sm text-suave">
              Los kilos son una <strong className="text-tinta">estimación</strong>, no una medición.{' '}
              <Link to="/impacto/metodologia" className="font-extrabold text-bosque-700 underline underline-offset-4">Cómo lo calculamos</Link>.
            </p>

            <div className="mt-8 grid gap-6 lg:grid-cols-2">
              <section className="rounded-tarjeta bg-white p-5 shadow-suave">
                <h2 className="text-2xl">Impacto por zona</h2>
                <p className="mb-4 mt-1 text-sm text-suave">Unidades recuperadas según el barrio del negocio.</p>
                <BarrasHorizontales titulo="Unidades recuperadas por zona" items={datos.byZone.map((z) => ({ nombre: z.label, valor: z.unitsRecovered }))} />
              </section>
              <section className="rounded-tarjeta bg-white p-5 shadow-suave">
                <h2 className="text-2xl">Impacto por categoría</h2>
                <p className="mb-4 mt-1 text-sm text-suave">Qué tipos de alimento se rescatan más.</p>
                <BarrasHorizontales titulo="Unidades recuperadas por categoría" items={datos.byCategory.map((c) => ({ nombre: c.category, valor: c.unitsRecovered }))} />
              </section>
            </div>
          </>
        )}
      </div>

      <section className="mt-10 rounded-tarjeta bg-bosque-900 p-6 text-crema sm:p-8">
        <h2 className="text-2xl text-white">El problema, con fuente oficial</h2>
        <p className="mt-3 text-hoja-200">
          Según el estudio del Departamento Nacional de Planeación (DNP) publicado en 2016, que usa balances de alimentos de la FAO de 2013,
          Colombia pierde y desperdicia cerca de <strong className="text-white">9,76 millones de toneladas de alimentos al año</strong>,
          el <strong className="text-white">34 %</strong> de la oferta nacional.
        </p>
        <p className="mt-2 text-sm text-hoja-200">
          Es una cifra del país, de hace años y de toda la cadena (producción, distribución y hogares): no es lo que RESCATTO recupera ni
          debe leerse como una comparación con las cifras de arriba.{' '}
          <a href="https://colaboracion.dnp.gov.co/CDT/Prensa/Publicaciones/P%C3%A9rdida%20y%20desperdicio%20de%20alimentos%20en%20colombia.pdf"
            target="_blank" rel="noopener noreferrer" className="font-extrabold text-white underline underline-offset-4">
            Ver el estudio del DNP
          </a>
        </p>
      </section>
    </div>
  );
}
