import { ArrowLeft, Clock, Info, MapPin, Navigation, PackageCheck, ShieldAlert, Wheat } from 'lucide-react';
import { Link, useParams } from 'react-router-dom';
import { publicacionesApi } from '../api/publicacionesApi.js';
import { ImagenProducto } from '../componentes/explorar/TarjetaPublicacion.jsx';
import Boton from '../componentes/ui/Boton.jsx';
import EstadoVacio from '../componentes/ui/EstadoVacio.jsx';
import { Esqueleto } from '../componentes/ui/Esqueleto.jsx';
import Insignia from '../componentes/ui/Insignia.jsx';
import { useConsulta } from '../hooks/useConsulta.js';
import { useUbicacion } from '../hooks/UbicacionContext.jsx';
import {
  describirVentana,
  esUrgente,
  formatearDistancia,
  formatearPrecio,
  tiempoRestante,
  TIPOS_NEGOCIO,
} from '../utilidades/formato.js';

export default function DetalleProducto() {
  const { id } = useParams();
  const { coordenadas } = useUbicacion();
  const { datos: producto, cargando, error } = useConsulta(
    (signal) => publicacionesApi.obtener(id, coordenadas, signal),
    [id, coordenadas],
  );

  if (cargando && !producto) {
    return (
      <div className="mx-auto max-w-5xl space-y-4 px-4 py-6" aria-busy="true" aria-label="Cargando producto">
        <Esqueleto className="aspect-[16/10] w-full rounded-tarjeta" />
        <Esqueleto className="h-9 w-2/3" />
        <Esqueleto className="h-24 w-full" />
      </div>
    );
  }

  if (error || !producto) {
    return (
      <EstadoVacio
        icono={PackageCheck}
        titulo="Este producto ya no está disponible"
        texto="Pudo agotarse, vencer su horario de recogida o haber sido retirado por el negocio. ¡Hay más cerca de ti!"
        accion={<Boton to="/explorar">Ver productos disponibles</Boton>}
      />
    );
  }

  const { name, description, imageUrl, rescuePrice, originalPrice, free, discountPercent, availableQuantity,
    pickupStart, pickupDeadline, pickupConditions, allergens, category, business, distanceKm } = producto;
  const urgente = esUrgente(pickupDeadline);
  const distancia = formatearDistancia(distanceKm);
  const enlaceMapa = `https://www.openstreetmap.org/?mlat=${business.latitude}&mlon=${business.longitude}#map=17/${business.latitude}/${business.longitude}`;

  return (
    <div className="mx-auto max-w-5xl px-4 pb-28 pt-4 sm:px-6 lg:pb-12">
      <Link to="/explorar" className="mb-4 inline-flex min-h-11 items-center gap-2 font-extrabold text-bosque-700 hover:text-bosque-900">
        <ArrowLeft className="size-5" aria-hidden="true" />
        Volver
      </Link>

      <div className="lg:grid lg:grid-cols-[minmax(0,1.1fr)_minmax(0,1fr)] lg:gap-10">
        <div className="relative overflow-hidden rounded-tarjeta shadow-suave">
          <ImagenProducto src={imageUrl} alt={`Foto de ${name}`} className="aspect-[4/3] w-full lg:aspect-square" />
          <div className="absolute left-4 top-4 flex gap-2">
            {free ? <Insignia variante="naranja">Gratis</Insignia> : discountPercent && <Insignia variante="oscura">-{discountPercent}%</Insignia>}
            <Insignia variante="arena">{category.name}</Insignia>
          </div>
        </div>

        <div className="mt-6 space-y-6 lg:mt-0">
          <div>
            <h1 className="text-3xl sm:text-4xl">{name}</h1>
            <p className="mt-2 flex flex-wrap items-center gap-x-2 text-suave">
              <span className="font-extrabold text-bosque-800">{business.name}</span>
              <span aria-hidden="true">·</span>
              {TIPOS_NEGOCIO[business.type]}
              {distancia && (
                <>
                  <span aria-hidden="true">·</span>
                  <span className="font-bold text-bosque-700">a {distancia}</span>
                </>
              )}
            </p>
          </div>

          <div className="flex flex-wrap items-end justify-between gap-3 rounded-tarjeta bg-hoja-50 p-5">
            <div>
              <p className="text-sm font-bold text-suave">Precio RESCATTO</p>
              <p className="flex items-baseline gap-3">
                <span className="font-display text-4xl font-bold text-bosque-800">{free ? 'Gratis' : formatearPrecio(rescuePrice)}</span>
                {originalPrice && !free && <span className="text-lg text-suave line-through">{formatearPrecio(originalPrice)}</span>}
              </p>
            </div>
            <p className={`text-sm font-extrabold ${availableQuantity <= 3 ? 'text-naranja-700' : 'text-bosque-700'}`}>
              {availableQuantity === 1 ? 'Queda 1 unidad' : `Quedan ${availableQuantity} unidades`}
            </p>
          </div>

          {description && <p className="text-lg leading-relaxed">{description}</p>}

          <dl className="space-y-4">
            <div className="flex gap-3">
              <Clock className={`mt-0.5 size-5 shrink-0 ${urgente ? 'text-naranja-600' : 'text-bosque-600'}`} aria-hidden="true" />
              <div>
                <dt className="text-sm font-bold text-suave">Horario de recogida</dt>
                <dd className="font-extrabold">{describirVentana(pickupStart, pickupDeadline)}</dd>
                <dd className={`text-sm font-bold ${urgente ? 'text-naranja-700' : 'text-suave'}`}>{tiempoRestante(pickupDeadline)}</dd>
              </div>
            </div>
            <div className="flex gap-3">
              <MapPin className="mt-0.5 size-5 shrink-0 text-bosque-600" aria-hidden="true" />
              <div>
                <dt className="text-sm font-bold text-suave">Dónde recoger</dt>
                <dd className="font-extrabold">{business.name}</dd>
                <dd>{business.address}{business.neighborhood && `, ${business.neighborhood}`} · {business.city}</dd>
                <dd>
                  <a href={enlaceMapa} target="_blank" rel="noopener noreferrer"
                    className="mt-1 inline-flex min-h-11 items-center gap-1.5 font-extrabold text-bosque-700 underline underline-offset-4 hover:text-bosque-900">
                    <Navigation className="size-4" aria-hidden="true" /> Ver en OpenStreetMap
                  </a>
                </dd>
              </div>
            </div>
            {pickupConditions && (
              <div className="flex gap-3">
                <Info className="mt-0.5 size-5 shrink-0 text-bosque-600" aria-hidden="true" />
                <div>
                  <dt className="text-sm font-bold text-suave">Condiciones de recogida</dt>
                  <dd>{pickupConditions}</dd>
                </div>
              </div>
            )}
          </dl>

          {allergens && (
            <section className="rounded-tarjeta border-2 border-naranja-100 bg-naranja-50 p-4" aria-label="Información de alérgenos">
              <h2 className="flex items-center gap-2 font-sans text-base font-extrabold text-naranja-700">
                <Wheat className="size-5" aria-hidden="true" /> Alérgenos informados por el negocio
              </h2>
              <p className="mt-1">{allergens}</p>
            </section>
          )}

          <aside className="flex gap-3 rounded-tarjeta bg-arena-100 p-4 text-sm text-suave" aria-label="Aviso de responsabilidad">
            <ShieldAlert className="mt-0.5 size-5 shrink-0 text-bosque-700" aria-hidden="true" />
            <p>
              <strong className="text-tinta">El negocio es responsable de la calidad e inocuidad del alimento</strong> y de la
              información que publica. RESCATTO no verifica ni garantiza que un producto sea apto para el consumo. Ante
              cualquier duda o alergia, pregunta directamente en el local.{' '}
              <Link to="/terminos" className="font-extrabold text-bosque-700 underline underline-offset-4">Ver términos</Link>.
            </p>
          </aside>
        </div>
      </div>

      <div className="fixed inset-x-0 bottom-16 z-30 border-t border-arena-200 bg-crema/95 p-3 backdrop-blur lg:hidden">
        <div className="mx-auto flex max-w-lg items-center justify-between gap-3 px-2">
          <p className="font-display text-2xl font-bold text-bosque-800">{free ? 'Gratis' : formatearPrecio(rescuePrice)}</p>
          <p className="text-sm font-bold text-suave">{tiempoRestante(pickupDeadline)}</p>
        </div>
      </div>
    </div>
  );
}
