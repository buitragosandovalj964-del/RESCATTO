import { clienteApi } from './apiClient.js';

export const notificacionesApi = {
  async listar({ soloNoLeidas = false, pagina = 0, tamano = 20 } = {}, signal) {
    const { data } = await clienteApi.http.get('/notifications', {
      params: { unreadOnly: soloNoLeidas, page: pagina, size: tamano },
      signal,
    });
    return data;
  },

  async contarNoLeidas(signal) {
    const { data } = await clienteApi.http.get('/notifications/unread-count', { signal });
    return data.count;
  },

  async marcarLeida(id) {
    const { data } = await clienteApi.http.post(`/notifications/${id}/read`);
    return data;
  },

  async marcarTodasLeidas() {
    const { data } = await clienteApi.http.post('/notifications/read-all');
    return data.updated;
  },
};
