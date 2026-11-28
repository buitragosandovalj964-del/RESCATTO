import { useCallback, useEffect, useState } from 'react';

/**
 * Carga datos asíncronos con estados de carga y error, y cancela la petición si el componente
 * se desmonta o cambian las dependencias (evita mostrar resultados viejos).
 * `funcion` recibe un AbortSignal para pasárselo a axios.
 */
export function useConsulta(funcion, dependencias) {
  const [estado, setEstado] = useState({ datos: null, cargando: true, error: null });
  const [intento, setIntento] = useState(0);

  useEffect(() => {
    const controlador = new AbortController();
    setEstado((previo) => ({ ...previo, cargando: true, error: null }));

    funcion(controlador.signal)
      .then((datos) => setEstado({ datos, cargando: false, error: null }))
      .catch((error) => {
        if (controlador.signal.aborted || error?.code === 'ERR_CANCELED') return;
        setEstado({ datos: null, cargando: false, error });
      });

    return () => controlador.abort();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...dependencias, intento]);

  const reintentar = useCallback(() => setIntento((valor) => valor + 1), []);
  return { ...estado, reintentar };
}

/** Mensaje legible a partir de un error de la API (ProblemDetail) o de red. */
export function mensajeDeError(error, porDefecto = 'No pudimos completar la acción. Inténtalo de nuevo.') {
  const detalle = error?.response?.data?.detail;
  if (detalle) return detalle;
  if (error?.code === 'ERR_NETWORK') return 'No hay conexión con el servidor. Revisa tu internet.';
  return porDefecto;
}
