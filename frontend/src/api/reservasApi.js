import { clienteApi } from './apiClient.js';

/** Reservas del cliente autenticado. El id del cliente sale del token en el backend, no se envía. */
export const reservasApi = {
  async crear(idPublicacion, cantidad) {
    const { data } = await clienteApi.http.post('/reservations', { listingId: idPublicacion, quantity: cantidad });
    return data;
  },

  async listar({ historial = false, pagina = 0, tamano = 20 } = {}, signal) {
    const { data } = await clienteApi.http.get('/reservations', {
      params: { history: historial, page: pagina, size: tamano },
      signal,
    });
    return data;
  },

  async cancelar(idReserva) {
    const { data } = await clienteApi.http.post(`/reservations/${idReserva}/cancel`);
    return data;
  },
};

// Máximo de unidades por reserva (debe coincidir con rescatto.reservation.max-quantity-per-reservation).
export const MAXIMO_POR_RESERVA = 5;
