import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import { LocateFixed } from 'lucide-react';
import { MapContainer, Marker, TileLayer, useMap, useMapEvents } from 'react-leaflet';
import { useEffect } from 'react';
import { CENTRO_BUCARAMANGA } from '../../hooks/UbicacionContext.jsx';
import Boton from '../ui/Boton.jsx';
import Campo from '../ui/Campo.jsx';

const ICONO_PIN = L.divIcon({
  className: 'marcador-contenedor',
  html: '<div class="marcador-precio" style="position:absolute;transform:translate(-50%,-115%)">Tu negocio</div>',
  iconSize: [0, 0],
});

function ClicEnMapa({ alElegir }) {
  useMapEvents({ click: (evento) => alElegir({ latitud: evento.latlng.lat, longitud: evento.latlng.lng }) });
  return null;
}

function SeguirPunto({ punto }) {
  const mapa = useMap();
  useEffect(() => {
    if (punto) mapa.flyTo([punto.latitud, punto.longitud], Math.max(mapa.getZoom(), 16), { duration: 0.6 });
  }, [mapa, punto]);
  return null;
}

/**
 * El negocio fija su ubicación tocando el mapa (o con GPS, o escribiendo las coordenadas).
 * Así RESCATTO nunca necesita un servicio de geocodificación: cero llamadas externas y sin límites de uso.
 */
export default function SelectorUbicacion({ punto, alCambiar, error }) {
  const usarGps = () => {
    navigator.geolocation?.getCurrentPosition(
      ({ coords }) => alCambiar({ latitud: coords.latitude, longitud: coords.longitude }),
      () => {},
      { timeout: 10_000 },
    );
  };
  const centro = punto ?? CENTRO_BUCARAMANGA;
  const alEscribir = (campo) => (evento) => {
    const valor = parseFloat(evento.target.value.replace(',', '.'));
    alCambiar({ ...(punto ?? CENTRO_BUCARAMANGA), [campo]: Number.isNaN(valor) ? '' : valor });
  };

  return (
    <fieldset>
      <legend className="mb-1.5 text-sm font-bold text-bosque-900">Ubicación en el mapa</legend>
      <p className="mb-3 text-sm text-suave">Toca el mapa para fijar dónde está tu negocio. Así los clientes te encuentran.</p>
      <div className="h-64 overflow-hidden rounded-tarjeta border-2 border-arena-200 sm:h-80">
        <MapContainer center={[centro.latitud, centro.longitud]} zoom={punto ? 16 : 13} className="size-full" aria-label="Mapa para elegir la ubicación">
          <TileLayer attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
            url="https://tile.openstreetmap.org/{z}/{x}/{y}.png" maxZoom={19} />
          <ClicEnMapa alElegir={alCambiar} />
          {punto && Number.isFinite(punto.latitud) && Number.isFinite(punto.longitud) && (
            <Marker position={[punto.latitud, punto.longitud]} icon={ICONO_PIN} />
          )}
          <SeguirPunto punto={punto} />
        </MapContainer>
      </div>
      <div className="mt-3 flex flex-wrap items-end gap-3">
        <Boton variante="suave" tamano="sm" icono={LocateFixed} onClick={usarGps}>Usar mi ubicación actual</Boton>
        <Campo className="w-36" etiqueta="Latitud" tipo="number" step="any" value={punto?.latitud ?? ''} onChange={alEscribir('latitud')} />
        <Campo className="w-36" etiqueta="Longitud" tipo="number" step="any" value={punto?.longitud ?? ''} onChange={alEscribir('longitud')} />
      </div>
      {error && <p role="alert" className="mt-2 text-sm font-semibold text-peligro">{error}</p>}
    </fieldset>
  );
}
