import { clienteApi } from './apiClient.js';

/** Elimina los parámetros vacíos para que la URL (y la API) solo vean filtros reales. */
function limpiar(parametros) {
  return Object.fromEntries(
    Object.entries(parametros).filter(([, valor]) => valor !== undefined && valor !== null && valor !== ''),
  );
}

/** API pública: no requiere sesión. */
export const publicacionesApi = {
  async buscar(filtros, signal) {
    const { data } = await clienteApi.http.get('/public/listings', { params: limpiar(filtros), signal });
    return data;
  },

  async obtener(id, coordenadas, signal) {
    const { data } = await clienteApi.http.get(`/public/listings/${id}`, {
      params: limpiar({ latitude: coordenadas?.latitud, longitude: coordenadas?.longitud }),
      signal,
    });
    return data;
  },

  async categorias(signal) {
    const { data } = await clienteApi.http.get('/public/categories', { signal });
    return data;
  },
};
