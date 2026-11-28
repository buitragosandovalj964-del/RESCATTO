import { ArrowUpRight } from 'lucide-react';
import { Link } from 'react-router-dom';
import { publicacionesApi } from '../api/publicacionesApi.js';
import Logo from '../componentes/layout/Logo.jsx';
import { useAuth } from '../auth/AuthContext.jsx';
import { destinoPorRol } from '../auth/RutaProtegida.jsx';
import { useConsulta } from '../hooks/useConsulta.js';

const entero = new Intl.NumberFormat('es-CO');

/** Microetiqueta editorial: mayúsculas con tracking amplio. */
function Etiqueta({ children, className = '' }) {
  return <p className={`text-xs font-extrabold uppercase tracking-[0.18em] ${className}`}>{children}</p>;
}

const PASOS = [
  ['01', 'Publica', 'El negocio sube lo que no alcanzó a vender: cantidad, precio rebajado u opción gratuita, y su ventana de recogida.', 'Negocio'],
  ['02', 'Reserva', 'Tú lo encuentras en la lista o en el mapa, apartas las unidades y recibes un código de seis caracteres.', 'Tú, desde el celular'],
  ['03', 'Recoge', 'Muestras el código en el mostrador y pagas allí. Cero pagos en línea, cero intermediarios.', 'Mostrador'],
];

/**
 * Landing. Estructura «Chapter Gates»: cada capítulo cambia de fondo y de carácter tipográfico.
 * Las cifras (excedentes disponibles, unidades rescatadas) vienen de la API: nada está escrito a mano.
 */
export default function Inicio() {
  const { usuario } = useAuth();
  const disponibles = useConsulta((signal) => publicacionesApi.buscar({ size: 1 }, signal), []);
  const impacto = useConsulta((signal) => publicacionesApi.impacto(null, signal), []);
  const totalDisponibles = disponibles.datos?.totalElements;
  const totales = impacto.datos?.totals;

  return (
    <div className="bg-crema text-tinta">
      {/* ------------------------------------------------ Capítulo 1: portada editorial */}
      <header className="relative overflow-hidden">
        <nav aria-label="Principal" className="mx-auto flex max-w-7xl items-center justify-between px-5 py-5 sm:px-8">
          <Logo />
          <ul className="flex items-center gap-1 text-sm font-extrabold sm:gap-3">
            <li className="hidden sm:block"><Link to="/explorar" className="rounded-full px-4 py-2 hover:bg-hoja-100">Explorar</Link></li>
            <li className="hidden sm:block"><Link to="/impacto" className="rounded-full px-4 py-2 hover:bg-hoja-100">Impacto</Link></li>
            <li>
              <Link to={usuario ? destinoPorRol(usuario) : '/ingresar'} className="rounded-full bg-bosque-900 px-5 py-2.5 text-crema transition-colors hover:bg-bosque-700">
                {usuario ? 'Mi panel' : 'Ingresar'}
              </Link>
            </li>
          </ul>
        </nav>

        <div className="mx-auto grid max-w-7xl gap-10 px-5 pb-16 pt-6 sm:px-8 lg:grid-cols-[minmax(0,1.5fr)_minmax(0,1fr)] lg:items-end lg:pb-24 lg:pt-10">
          <div>
            <Etiqueta className="text-naranja-700">Bucaramanga y su área metropolitana · Piloto</Etiqueta>
            <h1 className="mt-5 font-display font-semibold leading-[0.92] tracking-[-0.04em] text-bosque-950 [text-wrap:balance] text-[clamp(3rem,10.5vw,8.5rem)]">
              <span className="hero-linea block">Rescatamos</span>
              <span className="hero-linea block" style={{ animationDelay: '0.12s' }}>alimentos.</span>
              <span className="hero-linea block italic text-bosque-600" style={{ animationDelay: '0.24s' }}>Generamos</span>
              <span className="hero-linea block italic text-bosque-600" style={{ animationDelay: '0.36s' }}>oportunidades.</span>
            </h1>
            <p className="mt-8 max-w-[46ch] text-lg leading-relaxed text-suave sm:text-xl">
              Panaderías, cafeterías y restaurantes publican lo que les sobró hoy, todavía en perfecto estado.
              Tú lo reservas a mejor precio y lo recoges cerca de casa.
            </p>
            <div className="mt-8 flex flex-wrap items-center gap-x-8 gap-y-4">
              <Link to="/explorar" className="inline-flex min-h-14 items-center gap-3 rounded-full bg-naranja-600 px-8 text-lg font-extrabold text-white shadow-elevada transition-colors hover:bg-naranja-700">
                Ver qué hay cerca <ArrowUpRight className="size-5" aria-hidden="true" />
              </Link>
              <Link to="/registro" className="font-extrabold text-bosque-800 underline decoration-2 underline-offset-8 hover:text-bosque-950">Soy un negocio</Link>
            </div>
          </div>

          <figure className="relative mx-auto w-full max-w-md lg:mx-0 lg:max-w-none">
            <div className="hero-foto aspect-[4/5] overflow-hidden rounded-t-[999px] rounded-b-3xl bg-hoja-100">
              <img src="/demo/pan-artesanal.jpg" alt="Panes artesanales con semillas y espigas de trigo sobre una mesa oscura" className="size-full object-cover" />
            </div>
            <figcaption className="absolute -bottom-5 left-4 right-4 rounded-2xl bg-white p-4 shadow-elevada sm:left-auto sm:right-[-1rem] sm:w-64">
              <Etiqueta className="text-suave">Ahora mismo</Etiqueta>
              <p className="mt-1 font-display text-4xl font-bold tabular-nums text-bosque-800">
                {totalDisponibles == null ? '—' : entero.format(totalDisponibles)}
              </p>
              <p className="text-sm text-suave">excedentes disponibles para reservar</p>
            </figcaption>
          </figure>
        </div>
      </header>

      {/* ------------------------------------------------ Capítulo 2: registro (cómo funciona) */}
      <section aria-labelledby="como" className="bg-arena-100 py-20 sm:py-28">
        <div className="mx-auto max-w-7xl px-5 sm:px-8">
          <Etiqueta className="text-bosque-700">Cómo funciona</Etiqueta>
          <h2 id="como" className="mt-3 max-w-[18ch] font-display text-[clamp(2.2rem,6vw,4.5rem)] leading-none tracking-[-0.03em] [text-wrap:balance]">Tres movimientos. Ningún desperdicio.</h2>
          <ol className="mt-12 border-t-2 border-bosque-900">
            {PASOS.map(([numero, titulo, texto, actor]) => (
              <li key={numero} className="group grid gap-x-8 gap-y-2 border-b border-arena-300 py-7 transition-colors duration-300 hover:bg-crema sm:grid-cols-[6rem_minmax(0,1fr)_minmax(0,1.4fr)_10rem] sm:items-baseline sm:px-3">
                <span className="font-display text-5xl font-bold text-naranja-600 sm:text-6xl">{numero}</span>
                <h3 className="text-3xl sm:text-4xl">{titulo}</h3>
                <p className="max-w-[52ch] text-lg text-suave">{texto}</p>
                <span className="text-xs font-extrabold uppercase tracking-[0.18em] text-bosque-700 sm:text-right">{actor}</span>
              </li>
            ))}
          </ol>
        </div>
      </section>

      {/* ------------------------------------------------ Capítulo 3: para negocios (tono oscuro) */}
      <section aria-labelledby="negocios" className="bg-bosque-950 py-20 text-crema sm:py-28">
        <div className="mx-auto grid max-w-7xl gap-12 px-5 sm:px-8 lg:grid-cols-[minmax(0,1fr)_minmax(0,1.1fr)] lg:items-center">
          <div className="order-2 overflow-hidden rounded-3xl lg:order-1">
            <img src="/demo/panaderia-vitrina.jpg" alt="Vitrina de una panadería con panes y etiquetas de precio" loading="lazy" className="aspect-[4/3] size-full object-cover" />
          </div>
          <div className="order-1 lg:order-2">
            <Etiqueta className="text-naranja-500">Para negocios</Etiqueta>
            <h2 id="negocios" className="mt-3 font-display text-[clamp(2.2rem,6vw,4.5rem)] leading-none tracking-[-0.03em] text-white [text-wrap:balance]">Lo que sobra hoy también vale.</h2>
            <dl className="mt-8 divide-y divide-bosque-700 border-y border-bosque-700">
              {[
                ['Publicas en un minuto', 'Cantidad, precio o gratis, y horario de recogida. Tú decides.'],
                ['Cobras al entregar', 'Sin pasarelas ni comisiones de pago en línea en esta versión.'],
                ['Ves tus números reales', 'Ingresos, aprovechamiento y qué se rescata más, calculados de tus reservas.'],
              ].map(([clave, valor]) => (
                <div key={clave} className="grid gap-1 py-4 sm:grid-cols-[14rem_1fr] sm:gap-6">
                  <dt className="font-display text-xl font-semibold text-white">{clave}</dt>
                  <dd className="text-hoja-200">{valor}</dd>
                </div>
              ))}
            </dl>
            <Link to="/registro" className="mt-8 inline-flex min-h-14 items-center gap-3 rounded-full bg-crema px-8 text-lg font-extrabold text-bosque-950 transition-colors hover:bg-white">
              Registrar mi negocio <ArrowUpRight className="size-5" aria-hidden="true" />
            </Link>
          </div>
        </div>
      </section>

      {/* ------------------------------------------------ Capítulo 4: impacto real */}
      <section aria-labelledby="impacto" className="bg-hoja-100 py-20 sm:py-28">
        <div className="mx-auto max-w-7xl px-5 sm:px-8">
          <Etiqueta className="text-bosque-700">Impacto de la plataforma</Etiqueta>
          <h2 id="impacto" className="mt-3 max-w-[20ch] font-display text-[clamp(2.2rem,6vw,4.5rem)] leading-none tracking-[-0.03em] [text-wrap:balance]">Cifras que salen de reservas recogidas.</h2>
          <div className="mt-10 grid gap-8 sm:grid-cols-3">
            {[
              [totales && entero.format(totales.unitsRecovered), 'productos recuperados'],
              [totales && `≈ ${totales.estimatedKg.toLocaleString('es-CO', { minimumFractionDigits: 1 })} kg`, 'de alimento (estimado)'],
              [totales && entero.format(totales.participatingBusinesses), 'negocios participando'],
            ].map(([valor, etiqueta]) => (
              <div key={etiqueta} className="border-l-4 border-bosque-700 pl-5">
                <p className="font-display text-5xl font-bold tabular-nums text-bosque-900 sm:text-6xl">{valor ?? '—'}</p>
                <p className="mt-1 text-lg text-suave">{etiqueta}</p>
              </div>
            ))}
          </div>
          <p className="mt-8 max-w-[60ch] text-sm text-suave">
            Datos de una demostración con negocios ficticios. Los kilos son una estimación, no una medición.{' '}
            <Link to="/impacto/metodologia" className="font-extrabold text-bosque-800 underline underline-offset-4">Cómo lo calculamos</Link>
          </p>
          <Link to="/impacto" className="mt-5 inline-flex items-center gap-2 font-extrabold text-bosque-800 underline decoration-2 underline-offset-8">Ver todo el impacto <ArrowUpRight className="size-4" aria-hidden="true" /></Link>
        </div>
      </section>

      {/* ------------------------------------------------ Cierre */}
      <section className="mx-auto max-w-7xl px-5 py-24 sm:px-8 sm:py-32">
        <p className="font-display text-[clamp(2.6rem,9vw,7rem)] font-semibold leading-[0.95] tracking-[-0.04em] text-bosque-950 [text-wrap:balance]">
          Hay comida rica esperándote a pocas cuadras.
        </p>
        <Link to="/explorar" className="mt-10 inline-flex min-h-14 items-center gap-3 rounded-full bg-bosque-900 px-8 text-lg font-extrabold text-crema transition-colors hover:bg-bosque-700">
          Explorar productos <ArrowUpRight className="size-5" aria-hidden="true" />
        </Link>
      </section>

      <footer className="border-t border-arena-200 bg-arena-50 py-8">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-4 px-5 text-sm text-suave sm:px-8">
          <p>© 2026 RESCATTO · Proyecto de demostración con negocios ficticios.</p>
          <nav aria-label="Legal" className="flex gap-5 font-bold">
            <Link to="/impacto" className="hover:text-bosque-700">Impacto</Link>
            <Link to="/terminos" className="hover:text-bosque-700">Términos y responsabilidad</Link>
            <Link to="/privacidad" className="hover:text-bosque-700">Privacidad</Link>
          </nav>
        </div>
      </footer>
    </div>
  );
}
