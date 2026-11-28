import { clienteApi } from './apiClient.js';

/** API del negocio autenticado. El dueño sale del token; todas las rutas son "/me". */
export const negocioApi = {
  /** Devuelve null si el usuario aún no registró su negocio (404). */
  async obtenerMiNegocio(signal) {
    try {
      const { data } = await clienteApi.http.get('/businesses/me', { signal });
      return data;
    } catch (error) {
      if (error?.response?.status === 404) return null;
      throw error;
    }
  },

  async registrarNegocio(datos) {
    const { data } = await clienteApi.http.post('/businesses/me', datos);
    return data;
  },

  async actualizarNegocio(datos) {
    const { data } = await clienteApi.http.put('/businesses/me', datos);
    return data;
  },

  async obtenerPanel(dias, signal) {
    const { data } = await clienteApi.http.get('/businesses/me/dashboard', { params: { days: dias }, signal });
    return data;
  },

  // ----- Publicaciones -----
  async listarPublicaciones({ estado, pagina = 0, tamano = 20 } = {}, signal) {
    const { data } = await clienteApi.http.get('/businesses/me/listings', {
      params: { ...(estado ? { status: estado } : {}), page: pagina, size: tamano },
      signal,
    });
    return data;
  },

  async obtenerPublicacion(id, signal) {
    const { data } = await clienteApi.http.get(`/businesses/me/listings/${id}`, { signal });
    return data;
  },

  async crearPublicacion(datos) {
    const { data } = await clienteApi.http.post('/businesses/me/listings', datos);
    return data;
  },

  async actualizarPublicacion(id, datos) {
    const { data } = await clienteApi.http.put(`/businesses/me/listings/${id}`, datos);
    return data;
  },

  async publicar(id) {
    return (await clienteApi.http.post(`/businesses/me/listings/${id}/publish`)).data;
  },

  async pausar(id) {
    return (await clienteApi.http.post(`/businesses/me/listings/${id}/pause`)).data;
  },

  async cancelarPublicacion(id, motivo) {
    return (await clienteApi.http.post(`/businesses/me/listings/${id}/cancel`, { reason: motivo || null })).data;
  },

  // ----- Reservas del negocio -----
  async listarReservas({ historial = false, pagina = 0, tamano = 30 } = {}, signal) {
    const { data } = await clienteApi.http.get('/businesses/me/reservations', {
      params: { history: historial, page: pagina, size: tamano },
      signal,
    });
    return data;
  },

  async validarCodigo(idReserva, codigo) {
    return (await clienteApi.http.post(`/businesses/me/reservations/${idReserva}/pickup`, { code: codigo })).data;
  },
};
