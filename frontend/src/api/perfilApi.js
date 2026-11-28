import { clienteApi } from './apiClient.js';

export const perfilApi = {
  async actualizar({ nombre, telefono, nombreOrganizacion }) {
    const { data } = await clienteApi.http.put('/users/me', {
      fullName: nombre,
      phone: telefono || null,
      organizationName: nombreOrganizacion || null,
    });
    return data;
  },
};
