import { LocateFixed, MapPinOff, Search, SlidersHorizontal, TriangleAlert, X } from 'lucide-react';
import { lazy, Suspense, useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { publicacionesApi } from '../api/publicacionesApi.js';
import PanelFiltros, { ORDENES } from '../componentes/explorar/PanelFiltros.jsx';
import TarjetaPublicacion from '../componentes/explorar/TarjetaPublicacion.jsx';
import Boton from '../componentes/ui/Boton.jsx';
import EstadoVacio from '../componentes/ui/EstadoVacio.jsx';
import { Esqueleto, EsqueletoTarjeta } from '../componentes/ui/Esqueleto.jsx';
import { useConsulta } from '../hooks/useConsulta.js';
import { useMediaQuery } from '../hooks/useMediaQuery.js';
import { useUbicacion } from '../hooks/UbicacionContext.jsx';
import { formatearDistancia, formatearPrecio, tiempoRestante } from '../utilidades/formato.js';

// El mapa (Leaflet) pesa bastante: solo se descarga cuando se muestra.
const MapaPublicaciones = lazy(() => import('../componentes/explorar/MapaPublicaciones.jsx'));

const FILTROS_POR_DEFECTO = { q: '', categoryId: '', free: '', maxPrice: '', radiusKm: '10', sort: 'DISTANCE', businessType: '' };

const leerFiltros = (parametros) =>
  Object.fromEntries(Object.entries(FILTROS_POR_DEFECTO).map(([clave, defecto]) => [clave, parametros.get(clave) ?? defecto]));

export default function Explorar() {
  const [parametros, setParametros] = useSearchParams();
  const { coordenadas, origen, estado: estadoUbicacion, solicitar } = useUbicacion();
  const esEscritorio = useMediaQuery('(min-width: 1024px)');
  const [filtrosAbiertos, setFiltrosAbiertos] = useState(false);
  const [seleccionadaId, setSeleccionadaId] = useState(null);

  const filtros = leerFiltros(parametros);
  const vista = parametros.get('vista') === 'mapa' ? 'mapa' : 'lista';
  const [texto, setTexto] = useState(filtros.q);

  /** Los filtros viven en la URL: se puede compartir, y "atrás" funciona como se espera. */
  const actualizar = (cambios, reemplazar = false) => {
    setParametros(
      (previos) => {
        const siguientes = new URLSearchParams(previos);
        Object.entries(cambios).forEach(([clave, valor]) => {
          if (valor === '' || valor == null || valor === FILTROS_POR_DEFECTO[clave]) siguientes.delete(clave);
          else siguientes.set(clave, valor);
        });
        return siguientes;
      },
      { replace: reemplazar },
    );
  };

  // Búsqueda por texto con retraso: no se consulta en cada tecla.
  useEffect(() => {
    if (texto === filtros.q) return undefined;
    const temporizador = setTimeout(() => actualizar({ q: texto.trim() }, true), 400);
    return () => clearTimeout(temporizador);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [texto]);

  const categorias = useConsulta((signal) => publicacionesApi.categorias(signal), []);

  const clave = JSON.stringify([coordenadas, filtros]);
  const { datos, cargando, error, reintentar } = useConsulta(
    (signal) =>
      publicacionesApi.buscar(
        {
          latitude: coordenadas.latitud,
          longitude: coordenadas.longitud,
          radiusKm: filtros.radiusKm,
          q: filtros.q,
          categoryId: filtros.categoryId,
          free: filtros.free,
          maxPrice: filtros.maxPrice,
          businessType: filtros.businessType,
          sort: filtros.sort,
          size: 50,
        },
        signal,
      ),
    [clave],
  );

  const publicaciones = useMemo(() => datos?.content ?? [], [datos]);
  const seleccionada = publicaciones.find((publicacion) => publicacion.id === seleccionadaId);
  const filtrosActivos = [
    filtros.maxPrice, filtros.businessType, filtros.free,
    filtros.radiusKm !== '10' ? filtros.radiusKm : '', filtros.sort !== 'DISTANCE' ? filtros.sort : '',
  ].filter(Boolean).length;
  const hayBusqueda = Boolean(filtros.q || filtros.categoryId || filtrosActivos);

  const limpiarTodo = () => {
    setTexto('');
    setParametros(vista === 'mapa' ? { vista: 'mapa' } : {});
  };

  const mostrarMapa = esEscritorio || vista === 'mapa';
  const mostrarLista = esEscritorio || vista === 'lista';

  return (
    <div className="mx-auto max-w-7xl px-4 pb-8 pt-5 sm:px-6">
      <header className="mb-5 space-y-4">
        <div className={`flex-col gap-1 sm:flex-row sm:items-end sm:justify-between ${vista === 'mapa' ? 'hidden lg:flex' : 'flex'}`}>
          <div>
            <h1 className="text-3xl sm:text-4xl">Rescata algo rico cerca de ti</h1>
            <p className="mt-1 flex flex-wrap items-center gap-x-2 text-suave">
              <LocateFixed className="size-4 text-bosque-600" aria-hidden="true" />
              {origen === 'navegador' ? 'Cerca de tu ubicación' : 'Centro de Bucaramanga'}
              {origen !== 'navegador' && (
                <button
                  type="button"
                  onClick={solicitar}
                  disabled={estadoUbicacion === 'buscando'}
                  className="font-extrabold text-bosque-700 underline underline-offset-4 hover:text-bosque-900"
                >
                  {estadoUbicacion === 'buscando' ? 'Buscando…' : 'Usar mi ubicación'}
                </button>
              )}
            </p>
            {(estadoUbicacion === 'denegada' || estadoUbicacion === 'error' || estadoUbicacion === 'no-soportada') && (
              <p role="status" className="mt-1 text-sm font-semibold text-naranja-700">
                {estadoUbicacion === 'denegada'
                  ? 'No tenemos permiso para ver tu ubicación. Te mostramos el centro de Bucaramanga; puedes activarla en los ajustes del navegador.'
                  : 'No pudimos obtener tu ubicación. Te mostramos el centro de Bucaramanga.'}
              </p>
            )}
          </div>
        </div>

        <div className="flex gap-2">
          <div className="relative flex-1">
            <Search className="pointer-events-none absolute left-4 top-1/2 size-5 -translate-y-1/2 text-suave" aria-hidden="true" />
            <input
              type="search"
              value={texto}
              onChange={(evento) => setTexto(evento.target.value)}
              placeholder="Busca pan, almuerzo, frutas, tu panadería…"
              aria-label="Buscar productos"
              className="min-h-12 w-full rounded-full border-2 border-arena-200 bg-white pl-12 pr-4 text-base transition-colors hover:border-arena-300 focus:border-bosque-600"
            />
          </div>
          <button
            type="button"
            onClick={() => setFiltrosAbiertos(true)}
            className="relative grid size-12 shrink-0 place-items-center rounded-full border-2 border-arena-200 bg-white text-bosque-800 transition-colors hover:border-bosque-600"
            aria-label={`Filtros${filtrosActivos ? `, ${filtrosActivos} activos` : ''}`}
          >
            <SlidersHorizontal className="size-5" aria-hidden="true" />
            {filtrosActivos > 0 && (
              <span className="absolute -right-1 -top-1 grid size-5 place-items-center rounded-full bg-naranja-600 text-xs font-extrabold text-white">
                {filtrosActivos}
              </span>
            )}
          </button>
        </div>

        <div className="-mx-4 flex gap-2 overflow-x-auto px-4 pb-1 sin-barra-scroll sm:mx-0 sm:px-0" role="group" aria-label="Categorías">
          <ChipFiltro activo={!filtros.categoryId} alClic={() => actualizar({ categoryId: '' })}>Todo</ChipFiltro>
          <ChipFiltro activo={filtros.free === 'true'} alClic={() => actualizar({ free: filtros.free === 'true' ? '' : 'true' })}>
            Gratis
          </ChipFiltro>
          {(categorias.datos ?? []).map((categoria) => (
            <ChipFiltro
              key={categoria.id}
              activo={filtros.categoryId === String(categoria.id)}
              alClic={() => actualizar({ categoryId: filtros.categoryId === String(categoria.id) ? '' : String(categoria.id) })}
            >
              {categoria.name}
            </ChipFiltro>
          ))}
        </div>

        <div className="flex items-center justify-between gap-3 lg:hidden">
          <div role="tablist" aria-label="Vista" className="inline-flex rounded-full bg-arena-100 p-1">
            {[['lista', 'Lista'], ['mapa', 'Mapa']].map(([valor, etiqueta]) => (
              <button
                key={valor}
                type="button"
                role="tab"
                aria-selected={vista === valor}
                onClick={() => actualizar({ vista: valor === 'mapa' ? 'mapa' : '' })}
                className={`min-h-10 rounded-full px-5 text-sm font-extrabold transition-colors duration-200 ${
                  vista === valor ? 'bg-bosque-700 text-white shadow-suave' : 'text-suave'
                }`}
              >
                {etiqueta}
              </button>
            ))}
          </div>
          <p className="text-sm font-bold text-suave" aria-live="polite">
            {cargando ? 'Buscando…' : `${datos?.totalElements ?? 0} resultados`}
          </p>
        </div>
      </header>

      <div className="lg:grid lg:grid-cols-[minmax(0,1fr)_minmax(0,1.05fr)] lg:gap-6">
        {mostrarLista && (
          <section aria-label="Resultados" className="min-w-0">
            <p className="mb-3 hidden text-sm font-bold text-suave lg:block" aria-live="polite">
              {cargando ? 'Buscando…' : `${datos?.totalElements ?? 0} publicaciones · ${ORDENES[filtros.sort].toLowerCase()}`}
            </p>
            <ResultadoLista
              cargando={cargando}
              error={error}
              reintentar={reintentar}
              publicaciones={publicaciones}
              total={datos?.totalElements ?? 0}
              hayBusqueda={hayBusqueda}
              limpiarTodo={limpiarTodo}
              ampliarRadio={() => actualizar({ radiusKm: '25' })}
              radioActual={filtros.radiusKm}
              seleccionadaId={seleccionadaId}
              alSeleccionar={setSeleccionadaId}
            />
          </section>
        )}

        {mostrarMapa && (
          <section
            aria-label="Mapa"
            className="relative isolate z-0 h-[calc(100dvh-17rem)] min-h-80 lg:sticky lg:top-20 lg:h-[calc(100dvh-6.5rem)]"
          >
            <Suspense fallback={<Esqueleto className="size-full rounded-tarjeta" />}>
              <MapaPublicaciones
                publicaciones={publicaciones}
                centro={coordenadas}
                radioKm={Number(filtros.radiusKm)}
                seleccionadaId={seleccionadaId}
                alSeleccionar={setSeleccionadaId}
              />
            </Suspense>

            {seleccionada && (
              <Link
                to={`/producto/${seleccionada.id}`}
                className="animar-aparecer absolute inset-x-3 bottom-3 z-[500] flex items-center gap-3 rounded-tarjeta bg-white p-3 shadow-elevada"
              >
                {seleccionada.imageUrl && (
                  <img src={seleccionada.imageUrl} alt="" className="size-16 shrink-0 rounded-xl object-cover" />
                )}
                <span className="min-w-0 flex-1">
                  <span className="block truncate font-display text-lg font-semibold">{seleccionada.name}</span>
                  <span className="block truncate text-sm text-suave">
                    {seleccionada.business.name}
                    {seleccionada.distanceKm != null && ` · ${formatearDistancia(seleccionada.distanceKm)}`} · {tiempoRestante(seleccionada.pickupDeadline)}
                  </span>
                </span>
                <span className="font-display text-xl font-bold text-bosque-800">
                  {seleccionada.free ? 'Gratis' : formatearPrecio(seleccionada.rescuePrice)}
                </span>
              </Link>
            )}
            {seleccionada && (
              <button
                type="button"
                onClick={() => setSeleccionadaId(null)}
                aria-label="Cerrar tarjeta"
                className="absolute bottom-[5.6rem] right-4 z-[501] grid size-8 place-items-center rounded-full bg-white text-suave shadow-suave"
              >
                <X className="size-4" aria-hidden="true" />
              </button>
            )}
          </section>
        )}
      </div>

      <PanelFiltros
        abierto={filtrosAbiertos}
        alCerrar={() => setFiltrosAbiertos(false)}
        valores={filtros}
        alAplicar={(nuevos) => actualizar(nuevos)}
      />
    </div>
  );
}

function ChipFiltro({ activo, alClic, children }) {
  return (
    <button
      type="button"
      onClick={alClic}
      aria-pressed={activo}
      className={`min-h-10 shrink-0 rounded-full border-2 px-4 text-sm font-extrabold transition-colors duration-200 ${
        activo
          ? 'border-bosque-700 bg-bosque-700 text-white'
          : 'border-arena-200 bg-white text-tinta hover:border-bosque-500'
      }`}
    >
      {children}
    </button>
  );
}

function ResultadoLista({ cargando, error, reintentar, publicaciones, total, hayBusqueda, limpiarTodo, ampliarRadio,
  radioActual, seleccionadaId, alSeleccionar }) {
  if (cargando && publicaciones.length === 0) {
    return (
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-1 xl:grid-cols-2" aria-busy="true" aria-label="Cargando resultados">
        {Array.from({ length: 4 }, (_, indice) => <EsqueletoTarjeta key={indice} />)}
      </div>
    );
  }
  if (error) {
    return (
      <EstadoVacio
        icono={TriangleAlert}
        titulo="No pudimos cargar los productos"
        texto="Revisa tu conexión e inténtalo de nuevo."
        accion={<Boton onClick={reintentar}>Reintentar</Boton>}
      />
    );
  }
  if (publicaciones.length === 0) {
    return (
      <EstadoVacio
        icono={MapPinOff}
        titulo={hayBusqueda ? 'Nada coincide con tu búsqueda' : 'Aún no hay excedentes cerca'}
        texto={
          hayBusqueda
            ? 'Prueba con menos filtros o amplía la distancia.'
            : 'Los negocios publican a lo largo del día. Vuelve en un rato o amplía la distancia.'
        }
        accion={
          <div className="flex flex-wrap justify-center gap-3">
            {Number(radioActual) < 25 && <Boton variante="suave" onClick={ampliarRadio}>Ampliar a 25 km</Boton>}
            {hayBusqueda && <Boton variante="borde" onClick={limpiarTodo}>Limpiar filtros</Boton>}
          </div>
        }
      />
    );
  }
  return (
    <>
      <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-1 xl:grid-cols-2">
        {publicaciones.map((publicacion) => (
          <li key={publicacion.id} className="animar-aparecer">
            <TarjetaPublicacion
              publicacion={publicacion}
              activa={publicacion.id === seleccionadaId}
              alSeleccionar={alSeleccionar}
            />
          </li>
        ))}
      </ul>
      {total > publicaciones.length && (
        <p className="mt-5 text-center text-sm text-suave">
          Mostrando {publicaciones.length} de {total}. Acota la búsqueda para ver el resto.
        </p>
      )}
    </>
  );
}
