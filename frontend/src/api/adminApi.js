import { clienteApi } from './apiClient.js';

/** API del administrador. El backend exige el rol ADMIN en cada ruta; aquí solo se consumen. */
export const adminApi = {
  async listarNegocios({ estado, pagina = 0 } = {}, signal) {
    const { data } = await clienteApi.http.get('/admin/businesses', {
      params: { ...(estado ? { status: estado } : {}), page: pagina, size: 30 },
      signal,
    });
    return data;
  },
  async verificar(id) {
    return (await clienteApi.http.post(`/admin/businesses/${id}/verify`)).data;
  },
  async rechazar(id, motivo) {
    return (await clienteApi.http.post(`/admin/businesses/${id}/reject`, { reason: motivo })).data;
  },
  async suspender(id, motivo) {
    return (await clienteApi.http.post(`/admin/businesses/${id}/suspend`, { reason: motivo })).data;
  },
  async reactivar(id) {
    return (await clienteApi.http.post(`/admin/businesses/${id}/reactivate`)).data;
  },
};
