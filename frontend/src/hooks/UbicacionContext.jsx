import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';

/** Centro de Bucaramanga: se usa mientras la persona no comparta su ubicación (o si la niega). */
export const CENTRO_BUCARAMANGA = { latitud: 7.119, longitud: -73.123 };

const UbicacionContext = createContext(null);

/**
 * Ubicación de quien explora. Reglas:
 *  - Nunca se pide el permiso por sorpresa: solo al tocar "Usar mi ubicación"
 *    (salvo que el navegador ya lo tenga concedido, entonces se usa en silencio).
 *  - Si la niega o falla, se sigue con el centro de Bucaramanga y se explica por qué.
 *  - Es la API del navegador: no se llama a ningún servicio externo.
 */
export function UbicacionProvider({ children }) {
  const [coordenadas, setCoordenadas] = useState(CENTRO_BUCARAMANGA);
  const [origen, setOrigen] = useState('defecto'); // 'defecto' | 'navegador'
  const [estado, setEstado] = useState('inactiva'); // 'inactiva' | 'buscando' | 'denegada' | 'error' | 'no-soportada'

  const solicitar = useCallback(() => {
    if (!('geolocation' in navigator)) {
      setEstado('no-soportada');
      return;
    }
    setEstado('buscando');
    navigator.geolocation.getCurrentPosition(
      ({ coords }) => {
        setCoordenadas({ latitud: coords.latitude, longitud: coords.longitude });
        setOrigen('navegador');
        setEstado('inactiva');
      },
      (error) => setEstado(error.code === error.PERMISSION_DENIED ? 'denegada' : 'error'),
      { enableHighAccuracy: false, timeout: 10_000, maximumAge: 5 * 60_000 },
    );
  }, []);

  useEffect(() => {
    // Si el permiso ya estaba concedido, usarlo sin interrumpir.
    navigator.permissions
      ?.query({ name: 'geolocation' })
      .then((permiso) => {
        if (permiso.state === 'granted') solicitar();
      })
      .catch(() => {});
  }, [solicitar]);

  const valor = useMemo(
    () => ({ coordenadas, origen, estado, solicitar }),
    [coordenadas, origen, estado, solicitar],
  );
  return <UbicacionContext.Provider value={valor}>{children}</UbicacionContext.Provider>;
}

export function useUbicacion() {
  const contexto = useContext(UbicacionContext);
  if (!contexto) throw new Error('useUbicacion debe usarse dentro de <UbicacionProvider>');
  return contexto;
}
