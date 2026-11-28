import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import { useEffect, useMemo } from 'react';
import { Circle, MapContainer, Marker, TileLayer, useMap } from 'react-leaflet';
import { formatearPrecio } from '../../utilidades/formato.js';

/** Marcador con la etiqueta de precio (DivIcon): no depende de imágenes de icono que Vite no resolvería. */
function crearIcono(publicacion, activo) {
  const clases = ['marcador-precio', publicacion.free ? 'es-gratis' : '', activo ? 'es-activo' : '']
    .filter(Boolean)
    .join(' ');
  const texto = publicacion.free ? 'Gratis' : formatearPrecio(publicacion.rescuePrice);
  return L.divIcon({
    className: 'marcador-contenedor',
    html: `<div class="${clases}" style="position:absolute;transform:translate(-50%,-115%)">${texto}</div>`,
    iconSize: [0, 0],
  });
}

/** Ajusta el encuadre: a los resultados si los hay, o al centro de búsqueda. */
function AjustarVista({ publicaciones, centro }) {
  const mapa = useMap();
  useEffect(() => {
    const puntos = publicaciones.map((p) => [Number(p.business.latitude), Number(p.business.longitude)]);
    if (puntos.length === 0) {
      mapa.setView([centro.latitud, centro.longitud], 13);
      return;
    }
    mapa.fitBounds(L.latLngBounds([...puntos, [centro.latitud, centro.longitud]]), {
      padding: [48, 48],
      maxZoom: 16,
    });
  }, [mapa, publicaciones, centro]);
  return null;
}

/**
 * Mapa con OpenStreetMap + Leaflet. La atribución a OpenStreetMap es obligatoria por sus términos de uso.
 * Los mosaicos públicos de OSM sirven para desarrollo y demos de bajo tráfico; para producción con
 * mucho tráfico habría que usar un proveedor de mosaicos propio o de pago (ver docs/ARQUITECTURA.md).
 */
export default function MapaPublicaciones({ publicaciones, centro, radioKm, seleccionadaId, alSeleccionar }) {
  const iconos = useMemo(
    () => new Map(publicaciones.map((p) => [p.id, crearIcono(p, p.id === seleccionadaId)])),
    [publicaciones, seleccionadaId],
  );

  return (
    <MapContainer
      center={[centro.latitud, centro.longitud]}
      zoom={13}
      scrollWheelZoom
      className="size-full min-h-72 rounded-tarjeta"
      aria-label="Mapa de publicaciones cercanas"
    >
      <TileLayer
        attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
        url="https://tile.openstreetmap.org/{z}/{x}/{y}.png"
        maxZoom={19}
      />
      <Circle
        center={[centro.latitud, centro.longitud]}
        radius={radioKm * 1000}
        pathOptions={{ color: '#1f5a43', weight: 1.5, fillColor: '#4c9a6a', fillOpacity: 0.07, dashArray: '6 6' }}
      />
      <Circle
        center={[centro.latitud, centro.longitud]}
        radius={60}
        pathOptions={{ color: '#fff', weight: 3, fillColor: '#2a7255', fillOpacity: 1 }}
      />
      {publicaciones.map((publicacion) => (
        <Marker
          key={`${publicacion.id}-${publicacion.id === seleccionadaId}`}
          position={[Number(publicacion.business.latitude), Number(publicacion.business.longitude)]}
          icon={iconos.get(publicacion.id)}
          title={publicacion.name}
          zIndexOffset={publicacion.id === seleccionadaId ? 1000 : 0}
          eventHandlers={{ click: () => alSeleccionar(publicacion.id) }}
        />
      ))}
      <AjustarVista publicaciones={publicaciones} centro={centro} />
    </MapContainer>
  );
}
