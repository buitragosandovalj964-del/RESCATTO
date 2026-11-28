import { Clock, ImageOff, MapPin } from 'lucide-react';
import { memo } from 'react';
import { Link } from 'react-router-dom';
import Insignia from '../ui/Insignia.jsx';
import {
  esUrgente,
  formatearDistancia,
  formatearPrecio,
  tiempoRestanteCorto,
} from '../../utilidades/formato.js';

/** Imagen con respaldo: si no hay foto o falla, muestra un fondo de marca (nunca un hueco roto). */
export function ImagenProducto({ src, alt, className = '' }) {
  if (!src) {
    return (
      <div className={`grid place-items-center bg-hoja-100 text-bosque-500 ${className}`} role="img" aria-label={alt}>
        <ImageOff className="size-10" aria-hidden="true" />
      </div>
    );
  }
  return <img src={src} alt={alt} loading="lazy" decoding="async" className={`object-cover ${className}`} />;
}

/** Tarjeta de una publicación: precio y urgencia a la vista, bordes suaves y microinteracción al pasar el cursor. */
function TarjetaPublicacion({ publicacion, activa = false, alSeleccionar }) {
  const { id, name, imageUrl, rescuePrice, originalPrice, free, discountPercent, availableQuantity,
    pickupDeadline, business, distanceKm } = publicacion;
  const urgente = esUrgente(pickupDeadline);
  const distancia = formatearDistancia(distanceKm);

  return (
    <article
      className={`group relative overflow-hidden rounded-tarjeta bg-white shadow-suave transition-all duration-200 hover:-translate-y-0.5 hover:shadow-elevada ${
        activa ? 'ring-2 ring-bosque-600' : ''
      }`}
      onMouseEnter={() => alSeleccionar?.(id)}
    >
      <Link to={`/producto/${id}`} className="block rounded-tarjeta focus-visible:outline-offset-4">
        <div className="relative">
          <ImagenProducto
            src={imageUrl}
            alt={`Foto de ${name}`}
            className="aspect-[4/3] w-full transition-transform duration-500 group-hover:scale-[1.03]"
          />
          <div className="absolute left-3 top-3 flex flex-wrap gap-1.5">
            {free ? (
              <Insignia variante="naranja" className="shadow-suave">Gratis</Insignia>
            ) : (
              discountPercent && <Insignia variante="oscura" className="shadow-suave">-{discountPercent}%</Insignia>
            )}
          </div>
          {availableQuantity <= 3 && (
            <Insignia variante="arena" className="absolute bottom-3 left-3 shadow-suave">
              {availableQuantity === 1 ? '¡Última unidad!' : `Quedan ${availableQuantity}`}
            </Insignia>
          )}
        </div>

        <div className="space-y-2 p-4">
          <h3 className="line-clamp-2 font-display text-lg font-semibold leading-snug">{name}</h3>
          <p className="flex items-center gap-1.5 text-sm text-suave">
            <MapPin className="size-4 shrink-0" aria-hidden="true" />
            <span className="min-w-0 truncate">{business.name}</span>
            {distancia && <span className="shrink-0 font-bold text-bosque-700">· {distancia}</span>}
          </p>
          <div className="flex items-end justify-between gap-3 pt-1">
            <div className="flex flex-wrap items-baseline gap-x-2">
              <span className="font-display text-2xl font-bold text-bosque-800">
                {free ? 'Gratis' : formatearPrecio(rescuePrice)}
              </span>
              {originalPrice && !free && (
                <span className="text-sm text-suave line-through">{formatearPrecio(originalPrice)}</span>
              )}
            </div>
            <span
              className={`flex shrink-0 items-center gap-1 whitespace-nowrap text-sm font-bold ${urgente ? 'text-naranja-700' : 'text-suave'}`}
              title="Tiempo restante para recoger"
            >
              <Clock className="size-4" aria-hidden="true" />
              {tiempoRestanteCorto(pickupDeadline)}
            </span>
          </div>
        </div>
      </Link>
    </article>
  );
}

export default memo(TarjetaPublicacion);
